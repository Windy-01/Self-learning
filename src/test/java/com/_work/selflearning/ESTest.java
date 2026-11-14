package com._work.selflearning;

import java.util.List;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com._work.selflearning.entity.Question;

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
    
    Question question = new Question(null, Long.valueOf(1145), "choice", "", "Test Context Origin", List.of());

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
            .id(question.getQuestion_id())
            .document(question)
        );
        System.out.println("id:"+res.id());
    }

    @Test
    @Order(3)
    void get() throws Exception {
        GetResponse<Question> res = esClient.get(g -> g
            .index("test")
            .id(question.getQuestion_id()),
            Question.class
        );
        if (res.found()) {
            Question aimDoc = res.source();
            System.out.println("id:"+aimDoc.getQuestion_id()+"\tcontext:"+aimDoc.getStem_markup());
        }

    }

    @Test 
    @Order(4)
    void update() throws Exception {
        Question tQues = new Question("qwerty", Long.valueOf(1145), "choice", "", "Test Context Origin", List.of(new Question.option("A.","A word"), new Question.option("B.", "Blank")));
        UpdateResponse<Question> res = esClient.update(u -> u
            .index("test")
            .id(question.getQuestion_id())
            // .docAsUpsert(tdoc)
            .doc(tQues)
            .upsert(tQues), 
            Question.class
        );
    }

    // @Test 
    @Order(5)
    void delete() throws Exception {
        esClient.delete(d -> d
            .index("test")
            .id(question.getQuestion_id())
        );
        System.out.println("Sucessed delete!");
    }

    @Test 
    @Order(6)
    void search() throws Exception {
        SearchResponse<Question> res = esClient.search(s -> s
            .index("test")
            .query(q -> q
                .match(m -> m
                    .field("stem_markup")
                    .query("Test")
                )
            ),
            Question.class
        );
        List<Question> tQues = res.hits().hits().stream()
            // .map(Hit::source)
            .map(hit -> {
                Question q = hit.source();
                q.setQuestion_id(hit.id());
                return q;
            })
            .toList();
        System.out.println("result num:"+tQues.size());
        for(Question t : tQues) {
            System.out.println("id:"+t.getQuestion_id()+"\tcontext:"+t.getStem_markup());
        }
    }
}
