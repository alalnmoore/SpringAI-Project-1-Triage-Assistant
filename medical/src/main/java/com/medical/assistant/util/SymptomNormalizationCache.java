package com.medical.assistant.util;

import com.medical.assistant.store.kg.KgStore;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SymptomNormalizationCache {

    private static final Logger log = LoggerFactory.getLogger(SymptomNormalizationCache.class);

    private final KgStore kgStore;
    private final Map<String, String> normalizedVocabulary = new ConcurrentHashMap<>();

    public SymptomNormalizationCache(KgStore kgStore) {
        this.kgStore = kgStore;
    }

    @PostConstruct
    public void preloadVocabulary() {
        try {
            List<String> allSymptoms = kgStore.listAllSymptoms();
            for (String symptom : allSymptoms) {
                String normalized = trimToNull(symptom);
                if (normalized == null) {
                    continue;
                }
                normalizedVocabulary.putIfAbsent(canonical(normalized), normalized);
            }
            log.info("Symptom normalization vocabulary preloaded. size={}", normalizedVocabulary.size());
        } catch (Exception ex) {
            log.warn("Failed to preload symptom normalization vocabulary.", ex);
        }
    }

    /**
     * Resolve only by preloaded KG vocabulary.
     * Used by prepare pre-check to skip candidate confirmation when symptom is already standard.
     */
    public String resolveExactFromVocabulary(String rawSymptom) {
        String key = canonical(rawSymptom);
        String direct = normalizedVocabulary.get(key);
        return direct == null || direct.isBlank() ? null : direct;
    }

    private String canonical(String text) {
        if (text == null) {
            return "";
        }
        return text.trim().toLowerCase(Locale.ROOT)
                .replace(" ", "")
                .replace(",", "")
                .replace(".", "")
                .replace(";", "")
                .replace(":", "");
    }

    private String trimToNull(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
