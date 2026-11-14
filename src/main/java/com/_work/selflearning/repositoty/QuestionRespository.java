package com._work.selflearning.repositoty;

import org.springframework.stereotype.Repository;

import co.elastic.clients.elasticsearch.ElasticsearchClient;

@Repository 
public class QuestionRespository {
    private final ElasticsearchClient esClient;

    public QuestionRespository(ElasticsearchClient esClient) {
        this.esClient = esClient;
    }

}
