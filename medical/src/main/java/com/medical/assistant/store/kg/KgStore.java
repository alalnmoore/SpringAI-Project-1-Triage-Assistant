package com.medical.assistant.store.kg;

import com.medical.assistant.bo.consultation.DiseaseEvidenceResult;

import java.util.List;

public interface KgStore {

    List<DiseaseEvidenceResult> searchDiseaseEvidenceBySymptoms(List<String> symptoms,
                                                                List<String> mainSymptoms,
                                                                List<String> accompanyingSymptoms,
                                                                int limit);

    List<String> listAllSymptoms();
}
