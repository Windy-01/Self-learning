package com._work.selflearning;

import java.util.List;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com._work.selflearning.entity.QuestionContent;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.GetResponse;
import co.elastic.clients.elasticsearch.core.IndexResponse;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.UpdateResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.elasticsearch.nodes.NodesInfoResponse;

@SpringBootTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class ESTest {
    @Autowired 
    private ElasticsearchClient esClient;
    
    QuestionContent question = new QuestionContent(null, Long.valueOf(1145), "choice", "", "Test Context Origin", List.of());

    @Test 
    @Order(1)
    void nodesInfo() throws Exception {
        NodesInfoResponse nodesInfo = esClient.nodes().info();
        nodesInfo.nodes().forEach((nodeId, nodeInfo) -> {
            System.out.println("Node: " + nodeInfo.name() + ", IP: " + nodeInfo.ip());
        });
    }

    @Test 
    @Order(2)
    void insert() throws Exception {
        IndexResponse res = esClient.index(i -> i
            .index("test")
            .id(question.getQuestion_id().toString())
            .document(question)
        );
        System.out.println("id:"+res.id());
    }

    @Test
    @Order(3)
    void get() throws Exception {
        GetResponse<QuestionContent> res = esClient.get(g -> g
            .index("test")
            .id(question.getQuestion_id().toString()),
            QuestionContent.class
        );
        if (res.found()) {
            QuestionContent aimDoc = res.source();
            System.out.println("id:"+aimDoc.getQuestion_id()+"\tcontext:"+aimDoc.getStem_markup());
        }

    }

    @Test 
    @Order(4)
    void update() throws Exception {
        QuestionContent tQues = new QuestionContent(1L, 1L, "choice", "", "Test Context Origin", List.of(new QuestionContent.Option("A.","A word"), new QuestionContent.Option("B.", "Blank")));
        UpdateResponse<QuestionContent> res = esClient.update(u -> u
            .index("test")
            .id(question.getQuestion_id().toString())
            // .docAsUpsert(tdoc)
            .doc(tQues)
            .upsert(tQues), 
            QuestionContent.class
        );
    }

    // @Test 
    @Order(5)
    void delete() throws Exception {
        esClient.delete(d -> d
            .index("test")
            .id(question.getQuestion_id().toString())
        );
        System.out.println("Sucessed delete!");
    }

    @Test 
    @Order(6)
    void search() throws Exception {
        SearchResponse<QuestionContent> res = esClient.search(s -> s
            .index("test")
            .query(q -> q
                .match(m -> m
                    .field("stem_markup")
                    .query("Test")
                )
            ),
            QuestionContent.class
        );
        List<QuestionContent> tQues = res.hits().hits().stream()
            // .map(Hit::source)
            .map(hit -> {
                QuestionContent q = hit.source();
                q.setQuestion_id(Long.valueOf(hit.id()));
                return q;
            })
            .toList();
        System.out.println("result num:"+tQues.size());
        for(QuestionContent t : tQues) {
            System.out.println("id:"+t.getQuestion_id()+"\tcontext:"+t.getStem_markup());
        }
    }
}
