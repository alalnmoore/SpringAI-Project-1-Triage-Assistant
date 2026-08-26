package com.medical.assistant.bo.consultation;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.medical.assistant.workflow.MedicalTriageWorkflow;
import lombok.Data;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ConsultationState {

    // 会话id
    private Long conversationId;
    // userId
    private String userId;
    // 当前活跃的病患id
    private Long activeSubjectId;
    // 当前活跃的病例id
    private Long activeCaseId;
    // 当前是否在分诊中
    private Boolean triageActive = false;

    // 当前病患
    private Subject currentSubject;
    // 当前病例
    private CaseContext currentCaseContext;
    // 已知病患集合
    private List<Subject> knownSubjects = new ArrayList<>();
    // 病患身份解析的重试次数
    private Integer subjectResolveRetryCount = 0;
    // 用户可能在一开始输入的症状信息
    private String pendingCaseSeedMessage;
    // 用户可能在一开始输入的年龄
    private String pendingSubjectAgeText;
    // 用户一开始输入的性别
    private String pendingSubjectGender;

    public void setConversationId(String conversationId) {
        this.conversationId = parseLong(conversationId);
    }

    public void setConversationId(Long conversationId) {
        this.conversationId = conversationId;
    }

    public void setActiveSubjectId(Long activeSubjectId) {
        this.activeSubjectId = activeSubjectId;
        if (currentSubject != null && activeSubjectId != null) {
            currentSubject.setSubjectId(activeSubjectId);
        }
        if (currentCaseContext != null && activeSubjectId != null) {
            currentCaseContext.setSubjectId(activeSubjectId);
        }
    }

    public void setActiveCaseId(Long activeCaseId) {
        this.activeCaseId = activeCaseId;
        if (currentCaseContext != null && activeCaseId != null) {
            currentCaseContext.setCaseId(activeCaseId);
        }
    }

    public Subject currentSubject() {
        if (currentSubject == null) {
            currentSubject = new Subject();
        }
        currentSubject.setSubjectId(activeSubjectId);
        return currentSubject;
    }

    public void setCurrentSubject(Subject subject) {
        this.currentSubject = subject;
        if (subject == null) {
            return;
        }
        this.activeSubjectId = subject.getSubjectId();
    }

    public CaseContext currentCaseContext() {
        if (currentCaseContext == null) {
            currentCaseContext = new CaseContext();
        }
        currentCaseContext.setSubjectId(activeSubjectId);
        currentCaseContext.setCaseId(activeCaseId);
        return currentCaseContext;
    }

    public CaseContext currentCaseContextOrNull() {
        return currentCaseContext;
    }

    public List<Subject> getKnownSubjects() {
        List<Subject> subjects = new ArrayList<>();
        if (knownSubjects != null) {
            subjects.addAll(knownSubjects);
        }
        return subjects;
    }

    public void setKnownSubjects(List<Subject> knownSubjects) {
        this.knownSubjects = knownSubjects == null ? new ArrayList<>() : new ArrayList<>(knownSubjects);
    }

    public void addKnownSubject(Subject subject) {
        if (knownSubjects == null) {
            knownSubjects = new ArrayList<>();
        }
        for (int i = 0; i < knownSubjects.size(); i++) {
            Subject existing = knownSubjects.get(i);
            if (subject.getSubjectId().equals(existing.getSubjectId())) {
                knownSubjects.set(i, subject);
                return;
            }
        }
        knownSubjects.add(subject);
    }

    public Subject findKnownSubject(Long subjectId) {
        if (subjectId == null) {
            return null;
        }
        for (Subject subject : getKnownSubjects()) {
            if (subject != null && subjectId.equals(subject.getSubjectId())) {
                return subject;
            }
        }
        return null;
    }


    public boolean isTriageActive() {
        return Boolean.TRUE.equals(triageActive);
    }

    private String normalize(String value) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? "" : trimmed;
    }


    private Long parseLong(String value) {
        String normalized = normalize(value);
        if (normalized.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(normalized);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Long parseLongValue(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    @Data
    public static class Subject {
        // 病患编码（如 P0、P1，在当前会话内唯一）
        private String subjectCode;
        // 数据库主键ID
        private Long subjectId;
        // 显示名称（如"我"、"我妈"、"我女儿"）
        private String displayName;
        // 年龄文本（如"8岁"、"35岁"）
        private String ageText;
        // 性别（MALE / FEMALE）
        private String gender;
        // case_bind 失败重试次数
        private Integer caseBindRetryCount = 0;

        public void setSubjectId(String subjectId) {
            this.subjectId = parseLongValue(subjectId);
        }

        public void setSubjectId(Long subjectId) {
            this.subjectId = subjectId;
        }

        @JsonIgnore
        public String getRealAge() {
            if (!StringUtils.isBlank(ageText)) {
                return ageText.trim();
            }
            return "";
        }
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CaseContext {
        // 当前病例所属病患ID
        private Long subjectId;
        // 当前病例ID
        private Long caseId;
        // 用户原始症状描述
        private String rawSymptom;
        // 主诉或主要症状列表
        private List<String> mainSymptom;
        // 伴随症状列表
        private List<String> accompanyingSymptoms;
        // 症状持续时间
        private String duration;
        // 症状严重程度
        private String severity;
        // 起病方式或发作特点
        private String onset;
        // 诱发或加重因素
        private List<String> provokingFactors;
        // 缓解因素
        private List<String> relievingFactors;
        // 症状性质，如刺痛、胀痛、烧灼感等
        private String symptomQuality;
        // 症状部位
        private String symptomLocation;
        // 放射或牵涉部位
        private String radiation;
        // 症状变化过程或时间规律
        private String timeCourse;
        // 用户明确否认的危险信号
        private List<String> negativeDangerSigns = new ArrayList<>();
        // 心率原始值
        private String heartRate;
        // 收缩压或高压原始值
        private String systolicBloodPressure;
        // 血氧饱和度原始值
        private String spo2;
        // 腋温或体温原始值
        private String axillaryTemperature;
        // 血糖原始值
        private String bloodGlucose;
        // 血钾原始值
        private String bloodPotassium;
        // 是否判定为急症
        private Boolean emergency = false;
        // 待标准化的症状候选
        private List<SymptomForNormalization> symptomsForNormalization = new ArrayList<>();
        // 已完成标准化的症状明细
        private List<ResolvedSymptom> normalizedSymptomDetails = new ArrayList<>();
        // 已确认的标准症状集合
        private Set<String> normalizedConfirmedSymptoms = new LinkedHashSet<>();
        // 等待用户选择或确认的症状标准化片段
        private List<SymptomAlignmentSpan> normalizationPendingSpans = new ArrayList<>();
        // 最终回复内容
        private String finalAnswer;
        // 槽位追问轮次
        private Integer slotRoundCount = 0;
        // 当前轮正在追问的槽位目标
        private List<String> slotCurrentQuestionTargets = new ArrayList<>();
        // 当前槽位收集阶段
        private String slotPhase = MedicalTriageWorkflow.SLOT_PHASE_RAW;
        // 建议就诊科室
        private List<String> adviceDepartments = new ArrayList<>();
        // 槽位抽取无效结果重试次数
        private Integer slotExtractInvalidRetryCount = 0;
        // 症状标准化选择重试次数
        private Integer symptomAlignSelectRetryCount = 0;
        public void setSubjectId(String subjectId) {
            this.subjectId = parseLongValue(subjectId);
        }

        public void setSubjectId(Long subjectId) {
            this.subjectId = subjectId;
        }

        public void setCaseId(String caseId) {
            this.caseId = parseLongValue(caseId);
        }

        public void setCaseId(Long caseId) {
            this.caseId = caseId;
        }
    }

    @Data
    public static class SymptomAlignmentSpan {
        private String rawSymptom;
        private String querySymptom;
        private String symptomType;
        private List<String> candidateSymptoms = new ArrayList<>();
        private String selectedSymptom;
    }

    @Data
    public static class SymptomForNormalization {
        private String rawSymptom;
        private String querySymptom;
        private String symptomType;
    }

    @Data
    public static class ResolvedSymptom {
        private String rawSymptom;
        private String querySymptom;
        private String symptomType;
        private String normalizedSymptom;
    }
}
