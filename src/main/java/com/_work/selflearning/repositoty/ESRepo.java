package com._work.selflearning.repositoty;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import com._work.selflearning.entity.QuestionContent;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch.core.BulkResponse;
import co.elastic.clients.elasticsearch.core.GetResponse;
import co.elastic.clients.elasticsearch.core.IndexResponse;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.UpdateResponse;
import co.elastic.clients.elasticsearch.core.bulk.BulkOperation;
import co.elastic.clients.elasticsearch.core.bulk.BulkResponseItem;
import co.elastic.clients.elasticsearch.core.search.Hit;
import lombok.extern.slf4j.Slf4j;

/**
 * 题目搜索索引（Elasticsearch）。MySQL 是唯一真源，这里只是可随时重建的副本。
 *
 * 约定：
 * 1. 文档 ID 用 question.question_id 的字符串形式；
 * 2. 文档必须带 userid，所有查询都必须按 userid 过滤，避免跨学生串数据；
 * 3. 只索引题干（QuestionContent），答案不进索引。
 */
@Slf4j
@Repository
public class ESRepo {
    private static final String QuestionContentIndex = "selfLearningQuestionContentIndex";

    /** 题干字段用 text 参与相关性打分，userid/type 用 keyword/long 只做精确过滤。 */
    private static final String MAPPING = """
        {
          "properties": {
            "question_id": { "type": "long" },
            "userid":      { "type": "long" },
            "type":        { "type": "keyword" },
            "choice_mode": { "type": "keyword" },
            "stem_markup": { "type": "text" },
            "options": {
              "type": "nested",
              "properties": {
                "key":    { "type": "keyword" },
                "markup": { "type": "text" }
              }
            }
          }
        }
        """;

    private final ElasticsearchClient es;

    public ESRepo(ElasticsearchClient es) {
        this.es = es;
    }

    // ---------------- 索引 ----------------

    /** 索引不存在时按约定 mapping 创建；已存在则不动（不会覆盖已有数据）。 */
    public void ensureIndex() throws Exception {
        if (es.indices().exists(e -> e.index(QuestionContentIndex)).value()) {
            return;
        }
        es.indices().create(c -> c.index(QuestionContentIndex)
                .mappings(m -> m.withJson(new StringReader(MAPPING))));
        log.info("已创建 ES 索引: {}", QuestionContentIndex);
    }

    /** 全量重建用：删掉索引再按约定 mapping 重建，之后需要重新灌数据。 */
    public void recreateIndex() throws Exception {
        if (es.indices().exists(e -> e.index(QuestionContentIndex)).value()) {
            es.indices().delete(d -> d.index(QuestionContentIndex));
        }
        ensureIndex();
    }

    // ---------------- 文档写入 ----------------

    /** 按 question_id 写入（已存在则整篇覆盖），题目新增/修改后调用。 */
    public void upload(QuestionContent content) throws Exception {
        IndexResponse res = es.index(i -> i
            .index(QuestionContentIndex)
            .id(content.getQuestion_id().toString())
            .document(content)
        );
    }

    /** 批量写入，返回成功条数；失败项逐条记日志，由调用方决定是否重试。 */
    public int bulkUpload(List<QuestionContent> contents) throws Exception {
        if (contents == null || contents.isEmpty()) {
            return 0;
        }
        List<BulkOperation> operations = new ArrayList<>(contents.size());
        for (QuestionContent content : contents) {
            operations.add(BulkOperation.of(o -> o.index(i -> i
                .index(QuestionContentIndex)
                .id(content.getQuestion_id().toString())
                .document(content))));
        }
        BulkResponse res = es.bulk(b -> b.operations(operations));
        if (res.errors()) {
            for (BulkResponseItem item : res.items()) {
                if (item.error() != null) {
                    log.warn("ES 批量写入失败 id={} 原因={}", item.id(), item.error().reason());
                }
            }
        }
        return (int) res.items().stream().filter(item -> item.error() == null).count();
    }

    /** 局部更新，只覆盖传入文档里带的字段；文档不存在时按整篇插入。 */
    public void update(QuestionContent content) throws Exception {
        UpdateResponse<QuestionContent> res = es.update(u -> u
            .index(QuestionContentIndex)
            .id(content.getQuestion_id().toString())
            .doc(content)
            .upsert(content),
            QuestionContent.class
        );
    }

    /** 删除文档；文档不存在时 ES 返回 not_found，不抛异常。 */
    public void delete(String question_id) throws Exception {
        es.delete(d -> d
            .index(QuestionContentIndex)
            .id(question_id)
        );
    }

    // ---------------- 文档读取 ----------------

    /** 取单篇文档，不存在返回 null（不抛异常，交给调用方决定语义）。 */
    public QuestionContent get(String question_id) throws Exception {
        GetResponse<QuestionContent> res = es.get(g -> g
            .index(QuestionContentIndex)
            .id(question_id),
            QuestionContent.class
        );
        return res.found() ? res.source() : null;
    }

    /**
     * 按学生搜索题目。
     *
     * @param userid  必须传，作为 bool filter 强制生效，不会跨学生返回
     * @param keyword 为空时退化为「该学生全部题目」，按 question_id 倒序
     * @param page    从 0 开始
     * @param size    每页条数，<=0 取 10，上限 100
     */
    public SearchResult search(Long userid, String keyword, int page, int size) throws Exception {
        int safeSize = size <= 0 ? 10 : Math.min(size, 100);
        int from = Math.max(page, 0) * safeSize;
        boolean hasKeyword = keyword != null && !keyword.isBlank();

        SearchResponse<QuestionContent> res = es.search(s -> s
                .index(QuestionContentIndex)
                .from(from)
                .size(safeSize)
                .query(q -> q.bool(b -> {
                    b.filter(f -> f.term(t -> t.field("userid").value(FieldValue.of(userid.longValue()))));
                    if (hasKeyword) {
                        b.must(m -> m.multiMatch(mm -> mm
                                .query(keyword)
                                .fields("stem_markup", "options.markup")));
                    }
                    return b;
                }))
                .sort(so -> so.field(f -> f.field("question_id").order(SortOrder.Desc))),
                QuestionContent.class);

        List<QuestionContent> items = new ArrayList<>();
        for (Hit<QuestionContent> hit : res.hits().hits()) {
            QuestionContent content = hit.source();
            if (content == null) {
                continue;
            }
            // 以文档 ID 为准回填，避免文档里 question_id 缺失或与 ID 不一致
            content.setQuestion_id(Long.valueOf(hit.id()));
            items.add(content);
        }
        long total = res.hits().total() == null ? items.size() : res.hits().total().value();
        return new SearchResult(items, total);
    }

    /** 搜索结果：当前页文档 + 命中总数（分页用）。 */
    public record SearchResult(List<QuestionContent> items, long total) {
    }
}
