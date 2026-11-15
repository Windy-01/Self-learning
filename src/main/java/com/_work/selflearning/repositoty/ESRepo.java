package com._work.selflearning.repositoty;

import java.util.List;

import org.springframework.stereotype.Repository;

import com._work.selflearning.entity.QuestionContent;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.GetResponse;
import co.elastic.clients.elasticsearch.core.IndexResponse;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.UpdateResponse;

@Repository 
public class ESRepo {
    private static final String QuestionContentIndex = "selfLearningQuestionContentIndex";
    private final ElasticsearchClient es;

    public ESRepo(ElasticsearchClient es) {
        this.es = es;
    }

    public void upload(QuestionContent content) throws Exception {
        IndexResponse res = es.index(i -> i
            .index(QuestionContentIndex)
            .id(content.getQuestion_id().toString())
            .document(content)
        );
    }

    public QuestionContent get(String question_id) throws Exception {
        GetResponse<QuestionContent> res = es.get(g -> g
            .index(QuestionContentIndex)
            .id(question_id),
            QuestionContent.class
        );
        if (!res.found()) {
            throw new Exception();
        }
        return res.source();
    }

    public void update(QuestionContent content) throws Exception {
        UpdateResponse<QuestionContent> res = es.update(u -> u
            .index(QuestionContentIndex)
            .id(content.getQuestion_id().toString())
            // .docAsUpsert(tdoc)
            .doc(content)
            .upsert(content), 
            QuestionContent.class
        );
    }

    public void delete(String question_id) throws Exception {
        es.delete(d -> d
            .index(QuestionContentIndex)
            .id(question_id)
        );
    }

    public List<QuestionContent> search(String field, String quary) throws Exception {
        SearchResponse<QuestionContent> res = es.search(s -> s
            .index(QuestionContentIndex)
            .query(q -> q
                .match(m -> m
                    .field(field)
                    .query(quary)
                )
            ),
            QuestionContent.class
        );
        List<QuestionContent> searchRes = res.hits().hits().stream()
            // .map(Hit::source)
            .map(hit -> {
                QuestionContent q = hit.source();
                q.setQuestion_id(Long.valueOf(hit.id()));
                return q;
            })
            .toList();
        return searchRes;
    }

}
