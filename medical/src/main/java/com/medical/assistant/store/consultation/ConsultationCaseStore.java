package com.medical.assistant.store.consultation;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medical.assistant.bo.consultation.ConsultationState;
import com.medical.assistant.entity.ConsultationCaseDO;
import com.medical.assistant.mapper.ConsultationCaseMapper;
import com.medical.assistant.store.history.CaseSearchStore;
import com.medical.assistant.util.consultation.ConsultationCaseDocumentTextBuilder;
import com.medical.assistant.workflow.MedicalTriageWorkflow;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class ConsultationCaseStore extends ServiceImpl<ConsultationCaseMapper, ConsultationCaseDO> {

    @Autowired
    public ObjectMapper objectMapper;
    @Autowired
    public CaseSearchStore caseSearchStore;

    public ConsultationCaseDO create(Long conversationId,
                                     Long subjectId,
                                     String rawSymptom) {
        ConsultationCaseDO insert = new ConsultationCaseDO();
        insert.setConversationId(conversationId);
        insert.setSubjectId(subjectId);
        insert.setWorkflowNode("case_bind");
        insert.setRawSymptom(rawSymptom);
        save(insert);
        return insert;
    }

    public void updateSlotExtractedFields(ConsultationCaseDO patch) {
        if (patch == null || patch.getId() == null) {
            return;
        }
        updateById(patch);
    }

    /*
         SymptomAlignAskNode在consultation_case表中更新归一化症状
     */
    public void updateNormalizationResult(ConsultationState state,
                                          ConsultationState.CaseContext context,
                                          String workflowNode) {
        LambdaUpdateWrapper<ConsultationCaseDO> update = new LambdaUpdateWrapper<ConsultationCaseDO>()
                .eq(ConsultationCaseDO::getId, state.getActiveCaseId())
                .set(ConsultationCaseDO::getWorkflowNode, workflowNode)
                .set(ConsultationCaseDO::getNormalizedSymptomsJson, toJson(context.getNormalizedConfirmedSymptoms()))
                .set(ConsultationCaseDO::getNormalizedSymptomDetailsJson, toJson(context.getNormalizedSymptomDetails()));
        update(update);
    }


    /*
      RetrieveEvidenceNodeNode在consultation_case表中更新证据检索节点得到的科室集合
    */
    public void updateAdviceDepartments(ConsultationState state,
                                        List<String> departments,
                                        String workflowNode) {
        if (!hasActiveCase(state)) {
            return;
        }
        LambdaUpdateWrapper<ConsultationCaseDO> update = new LambdaUpdateWrapper<ConsultationCaseDO>()
                .eq(ConsultationCaseDO::getId, state.getActiveCaseId())
                .set(ConsultationCaseDO::getWorkflowNode, workflowNode)
                .set(ConsultationCaseDO::getAdviceDepartmentsJson, toJson(departments));
        update(update);
    }

    /*
        ComposeAnswerNode或者EmergencyAssessNode在consultation_case表中更新最终的分诊结果
    */
    public void finishWithFinalAnswer(ConsultationState state,
                                      String workflowNode,
                                      String outcome,
                                      String finalAnswer) {
        if (!hasActiveCase(state)) {
            return;
        }
        // 更新consultation_case表
        ConsultationState.CaseContext context = state.currentCaseContextOrNull();
        LocalDateTime now = LocalDateTime.now();
        LambdaUpdateWrapper<ConsultationCaseDO> update = new LambdaUpdateWrapper<ConsultationCaseDO>()
                .eq(ConsultationCaseDO::getId, state.getActiveCaseId())
                .set(ConsultationCaseDO::getWorkflowNode, workflowNode)
                .set(ConsultationCaseDO::getFinalTriageAdvice, finalAnswer)
                .set(ConsultationCaseDO::getEmergency, Boolean.TRUE.equals(context.getEmergency()) ? 1 : 0)
                .set(ConsultationCaseDO::getNormalFinished, 1)
                .set(ConsultationCaseDO::getTerminalReason, outcome);
        update(update);

        // 将用户的case信息更新到向量库
        upsertFinishedCaseSnapshot(state, context, now);

    }

    /*
         除了SubjectResolve，ComposeAnswerNode和EmergencyAssessNode之外其他节点在非正常终止时
         更新consultation_case表中的分诊结果
     */
    public void markTerminal(Long caseId,
                             String workflowNode,
                             String outcome,
                             String finalTriageAdvice) {
        LambdaUpdateWrapper<ConsultationCaseDO> update = new LambdaUpdateWrapper<ConsultationCaseDO>()
                .eq(ConsultationCaseDO::getId, caseId)
                .set(ConsultationCaseDO::getWorkflowNode, workflowNode)
                .set(ConsultationCaseDO::getNormalFinished, 0)
                .set(ConsultationCaseDO::getTerminalReason, outcome);
        if (hasText(finalTriageAdvice)) {
            update.set(ConsultationCaseDO::getFinalTriageAdvice, finalTriageAdvice);
        }
        update(update);
    }


    private boolean hasActiveCase(ConsultationState state) {
        return state != null
                && state.getConversationId() != null
                && state.getActiveSubjectId() != null
                && state.getActiveCaseId() != null;
    }

    private void upsertFinishedCaseSnapshot(ConsultationState state,
                                            ConsultationState.CaseContext context,
                                            LocalDateTime now) {
        String caseSummary = ConsultationCaseDocumentTextBuilder.fromContext(context);
        if (!hasText(caseSummary)) {
            return;
        }
        // upsert方法将文档数据添加到向量库
        caseSearchStore.upsert(new CaseSearchStore.ConsultationCaseDocument(
                state.getUserId(),  // userId作为元数据
                idText(state.getConversationId()), // conversationId作为元数据
                idText(state.getActiveSubjectId()), // activeSubjectId作为元数据
                idText(state.getActiveCaseId()), // activeCaseId作为元数据
                caseSummary, // 向量文本
                caseSummary, // 作为元数据的症状摘要
                now, // 作为元数据的病例创建时间
                firstNonBlank(context.getFinalAnswer(), ""), // 作为元数据的最终诊断结果
                context.getAdviceDepartments(), // 作为元数据的最终建议科室
                context.getEmergency())); // 作为元数据的是否急症判断
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? List.of() : value);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }

    private String firstNonBlank(String value, String defaultValue) {
        return hasText(value) ? value.trim() : defaultValue;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String idText(Long id) {
        return id == null ? "" : String.valueOf(id);
    }
}
