package com.medical.assistant.service.index;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.DeleteByQueryRequest;
import co.elastic.clients.elasticsearch.indices.ExistsRequest;
import com.medical.assistant.properties.SymptomVectorStoreProperties;
import com.medical.assistant.store.kg.KgStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class SymptomVectorIndexService {

    private static final Logger log = LoggerFactory.getLogger(SymptomVectorIndexService.class);
    private static final int EMBEDDING_TEXT_BATCH_LIMIT = 10;

    @Autowired
    private KgStore kgStore;
    @Autowired
    private VectorStore symptomElasticsearchVectorStore;

    public SymptomVectorIndexResult rebuild() {

        List<String> rawSymptoms = kgStore.listAllSymptoms();

        int written = 0;
        int failed = 0;
        // DashScope embedding 接口单次最多接收 10 条文本，超过该限制会导致整批写入失败。
        for (int from = 0; from < rawSymptoms.size(); from += EMBEDDING_TEXT_BATCH_LIMIT) {
            List<String> batch = rawSymptoms.subList(from, Math.min(from + EMBEDDING_TEXT_BATCH_LIMIT, rawSymptoms.size()));
            try {
                symptomElasticsearchVectorStore.add(toDocuments(batch));
                written += batch.size();
            } catch (Exception ex) {
                failed += batch.size();
                log.warn("symptom vector batch write failed. from={} size={}", from, batch.size(), ex);
            }
        }
        return new SymptomVectorIndexResult(rawSymptoms.size(), written,
                failed, "rebuild completed");

    }

    private List<Document> toDocuments(List<String> symptoms) {
        List<Document> documents = new ArrayList<>();
        for (String symptom : symptoms) {
            documents.add(Document.builder()
                    .text(symptom)
                    .build());
        }
        return documents;
    }

    public record SymptomVectorIndexResult(int totalSymptoms,
                                           int written,
                                           int failed,
                                           String message) {
    }
}
