package com.medical.assistant.config;

import com.medical.assistant.properties.ExternalEsProperties;
import com.medical.assistant.properties.MedicalCaseVectorStoreProperties;
import com.medical.assistant.properties.SymptomVectorStoreProperties;
import org.elasticsearch.client.RestClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.elasticsearch.ElasticsearchVectorStore;
import org.springframework.ai.vectorstore.elasticsearch.ElasticsearchVectorStoreOptions;
import org.springframework.ai.vectorstore.elasticsearch.SimilarityFunction;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class VectorStoreConfig {

    @Bean("medicalCaseElasticsearchVectorStore")
    public VectorStore medicalCaseElasticsearchVectorStore(RestClient restClient,
                                                           EmbeddingModel embeddingModel,
                                                           ExternalEsProperties esProperties,
                                                           MedicalCaseVectorStoreProperties properties) {
        return buildElasticsearchVectorStore(
                restClient,
                embeddingModel,
                properties.getIndexName(),
                esProperties.getEmbeddingDims(),
                properties.isInitializeSchema());
    }

    @Bean("symptomElasticsearchVectorStore")
    public VectorStore symptomElasticsearchVectorStore(RestClient restClient,
                                                       EmbeddingModel embeddingModel,
                                                       ExternalEsProperties esProperties,
                                                       SymptomVectorStoreProperties properties) {
        return buildElasticsearchVectorStore(
                restClient,
                embeddingModel,
                properties.getIndexName(),
                esProperties.getEmbeddingDims(),
                true);
    }

    private VectorStore buildElasticsearchVectorStore(RestClient restClient,
                                                      EmbeddingModel embeddingModel,
                                                      String indexName,
                                                      int dimensions,
                                                      boolean initializeSchema) {
        ElasticsearchVectorStoreOptions options = new ElasticsearchVectorStoreOptions();
        options.setIndexName(indexName);
        options.setDimensions(dimensions);
        options.setSimilarity(SimilarityFunction.cosine);
        options.setEmbeddingFieldName("embedding");
        return ElasticsearchVectorStore.builder(restClient, embeddingModel)
                .options(options)
                .initializeSchema(initializeSchema)
                .build();
    }
}
