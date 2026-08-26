package com.medical.assistant.controller;

import com.medical.assistant.vo.ApiResponse;
import com.medical.assistant.service.index.SymptomVectorIndexService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/symptom-index")
public class AdminSymptomIndexController {

    private final SymptomVectorIndexService symptomVectorIndexService;

    public AdminSymptomIndexController(SymptomVectorIndexService symptomVectorIndexService) {
        this.symptomVectorIndexService = symptomVectorIndexService;
    }

    @PostMapping("/rebuild")
    public ApiResponse<SymptomVectorIndexService.SymptomVectorIndexResult> rebuild() {
        return ApiResponse.success(symptomVectorIndexService.rebuild());
    }
}
