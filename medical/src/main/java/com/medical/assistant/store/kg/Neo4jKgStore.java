package com.medical.assistant.store.kg;

import com.medical.assistant.bo.consultation.DiseaseEvidenceResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class Neo4jKgStore implements KgStore {

    private static final Logger log = LoggerFactory.getLogger(Neo4jKgStore.class);

    private static final String DISEASE_EVIDENCE_QUERY = """
            MATCH (s:Symptom)<-[:has_symptom]-(d:Disease)
            WHERE s.name IN $symptoms
            WITH d, collect(DISTINCT s.name) AS matchedSymptoms
            WITH d,
                 matchedSymptoms,
                 [x IN matchedSymptoms WHERE x IN $mainSymptoms] AS matchedMainSymptoms
            WHERE size(matchedMainSymptoms) > 0
            MATCH (d)-[:belongs_to]->(dept:Department)
            WITH d,
                 dept,
                 matchedSymptoms,
                 matchedMainSymptoms,
                 [x IN matchedSymptoms WHERE x IN $accompanyingSymptoms] AS matchedAccompanyingSymptoms,
                 size(matchedMainSymptoms) AS mainHit,
                 size(matchedSymptoms) AS hit
            RETURN d.name AS disease,
                   d.desc AS diseaseDesc,
                   dept.name AS department,
                   hit,
                   matchedMainSymptoms,
                   matchedAccompanyingSymptoms,
                   mainHit AS mainSymptomMatchedCount
            ORDER BY mainSymptomMatchedCount DESC, hit DESC, disease ASC
            LIMIT $limit
            """;
    private static final String ALL_SYMPTOMS_QUERY = """
            MATCH (s:Symptom)
            RETURN DISTINCT s.name AS symptom
            ORDER BY symptom ASC
            """;

    private final Neo4jClient neo4jClient;

    public Neo4jKgStore(Neo4jClient neo4jClient) {
        this.neo4jClient = neo4jClient;
    }

    @Override
    public List<DiseaseEvidenceResult> searchDiseaseEvidenceBySymptoms(List<String> symptoms,
                                                                       List<String> mainSymptoms,
                                                                       List<String> accompanyingSymptoms,
                                                                       int limit) {
        List<String> normalized = normalizeSymptoms(symptoms);
        if (normalized.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> normalizedMain = normalizeSymptoms(mainSymptoms);
        List<String> normalizedAccompanying = normalizeSymptoms(accompanyingSymptoms);

        int safeLimit = limit > 0 ? limit : 10;
        try {
            Map<String, Object> params = Map.of(
                    "symptoms", normalized,
                    "mainSymptoms", normalizedMain,
                    "accompanyingSymptoms", normalizedAccompanying,
                    "limit", safeLimit);
            List<DiseaseEvidenceResult> rows = new ArrayList<>();
            for (Map<String, Object> record : neo4jClient.query(DISEASE_EVIDENCE_QUERY).bindAll(params).fetch().all()) {
                List<String> matchedMainSymptoms = asStringList(record.get("matchedMainSymptoms"));
                List<String> matchedAccompanyingSymptoms = asStringList(record.get("matchedAccompanyingSymptoms"));
                int mainSymptomMatchedCount = asInt(record.get("mainSymptomMatchedCount"), matchedMainSymptoms.size());
                rows.add(new DiseaseEvidenceResult(
                        asString(record.get("disease")),
                        asString(record.get("diseaseDesc")),
                        asString(record.get("department")),
                        asLong(record.get("hit"), 0L),
                        matchedMainSymptoms,
                        matchedAccompanyingSymptoms,
                        mainSymptomMatchedCount,
                        ""));
            }
            return rows;
        } catch (Exception ex) {
            log.warn("KG disease evidence query failed. symptoms={}", normalized, ex);
            return Collections.emptyList();
        }
    }


    @Override
    public List<String> listAllSymptoms() {
        try {
            List<String> rows = new ArrayList<>();
            for (Map<String, Object> record : neo4jClient.query(ALL_SYMPTOMS_QUERY).fetch().all()) {
                String value = asString(record.get("symptom"));
                if (value == null || value.isBlank()) {
                    continue;
                }
                rows.add(value.trim());
            }
            return rows;
        } catch (Exception ex) {
            log.warn("KG all symptoms query failed.", ex);
            return Collections.emptyList();
        }
    }

    private List<String> normalizeSymptoms(List<String> symptoms) {
        if (symptoms == null || symptoms.isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String symptom : symptoms) {
            if (symptom == null) {
                continue;
            }
            String normalized = symptom.trim();
            if (!normalized.isBlank()) {
                unique.add(normalized);
            }
        }
        return new ArrayList<>(unique);
    }

    private List<String> asStringList(Object value) {
        if (!(value instanceof List<?> values)) {
            return Collections.emptyList();
        }
        List<String> results = new ArrayList<>();
        for (Object item : values) {
            if (item != null) {
                results.add(item.toString());
            }
        }
        return results;
    }

    private String asString(Object value) {
        return value == null ? "" : value.toString();
    }

    private long asLong(Object value, long defaultValue) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return defaultValue;
        }
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    private int asInt(Object value, int defaultValue) {
        long parsed = asLong(value, defaultValue);
        return parsed > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) parsed;
    }
}
