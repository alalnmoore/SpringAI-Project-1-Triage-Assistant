package com.medical.assistant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("consultation_case")
public class ConsultationCaseDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long conversationId;
    private Long subjectId;
    private String workflowNode;
    private Integer normalFinished;
    private String terminalReason;
    private String rawSymptom;
    private String mainSymptomJson;
    private String accompanyingSymptomsJson;
    private String onset;
    private String provokingFactorsJson;
    private String relievingFactorsJson;
    private String symptomQuality;
    private String symptomLocation;
    private String radiation;
    private String timeCourse;
    private String negativeDangerSignsJson;
    private String heartRate;
    private String systolicBloodPressure;
    private String spo2;
    private String axillaryTemperature;
    private String bloodGlucose;
    private String bloodPotassium;
    private Integer emergency;
    private String normalizedSymptomsJson;
    private String normalizedSymptomDetailsJson;
    private String adviceDepartmentsJson;
    private String duration;
    private String severity;
    private String finalTriageAdvice;
    private String lastQuestion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;

    public void setConversationId(String conversationId) {
        this.conversationId = parseId(conversationId);
    }

    public void setConversationId(Long conversationId) {
        this.conversationId = conversationId;
    }

    public void setSubjectId(String subjectId) {
        this.subjectId = parseId(subjectId);
    }

    public void setSubjectId(Long subjectId) {
        this.subjectId = subjectId;
    }

    private Long parseId(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
