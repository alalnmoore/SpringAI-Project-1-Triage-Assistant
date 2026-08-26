package com.medical.assistant.util.consultation;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medical.assistant.bo.consultation.ConsultationState;
import com.medical.assistant.entity.ConsultationCaseDO;

import java.util.Collection;
import java.util.List;

public final class ConsultationCaseDocumentTextBuilder {

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {
    };

    private ConsultationCaseDocumentTextBuilder() {
    }

    // 构造病例文档的文本内容
    public static String fromContext(ConsultationState.CaseContext context) {
        StringBuilder builder = new StringBuilder();
        if (context == null) {
            return "";
        }
        // 原始症状字符串
        append(builder, context.getRawSymptom());
        // 主诉
        append(builder, join(context.getMainSymptom()));
        // 伴随症状
        append(builder, join(context.getAccompanyingSymptoms()));
        // 归一化症状
        append(builder, join(context.getNormalizedConfirmedSymptoms()));
        // 持续时间
        append(builder, context.getDuration());
        // 严重成都
        append(builder, context.getSeverity());
        return builder.toString().trim();
    }


    private static void append(StringBuilder builder, String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        if (builder.length() > 0) {
            builder.append('\n');
        }
        builder.append(text.trim());
    }

    private static String join(Collection<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        return String.join(" ", values);
    }
}
