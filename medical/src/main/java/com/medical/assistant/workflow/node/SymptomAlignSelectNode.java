package com.medical.assistant.workflow.node;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;

import java.util.LinkedHashMap;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.medical.assistant.bo.consultation.ConsultationState;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class SymptomAlignSelectNode extends AbstractSymptomAlignWorkflowNode {

    private static final int SYMPTOM_ALIGN_MAX_INVALID_SELECTIONS = MAX_WAIT_RETRIES;
    private static final Pattern CANDIDATE_INDEX_PATTERN = Pattern.compile("\\b(\\d+)\\b");

    private static final String SYMPTOM_ALIGN_CHOICE_SYSTEM_PROMPT = """
            你是问诊流程中的症状候选选择解析节点。
            判断用户回答是选择某个候选、选择以上都不是，还是无效回答。
            候选项已经写在 questionText 中，不得编造症状。
            """.stripIndent();

    private static final String SYMPTOM_ALIGN_CHOICE_INSTRUCTION = """
            规则：
            - selectionType 只能是 PICK、NONE、INVALID。
            - selectionType 为 PICK 时，selectedSymptom 直接返回用户选择的候选文本，不要带序号或选项前缀。
            - selectedSymptom 必须来自 questionText 中的候选项。
            - selectionType 为 NONE 或 INVALID 时，selectedSymptom 置空。
            - 只有用户明确拒绝全部候选时才使用 NONE。
            - 用户意图无法安全映射时使用 INVALID。
            """.stripIndent();

    private ReactAgent symptomAlignChoiceAgent;

    @Override
    protected String nodeId() {
        return NODE_SYMPTOM_ALIGN_SELECT;
    }

    @PostConstruct
    void init() {
        initializeCommonAgents();
        this.symptomAlignChoiceAgent = createAgent("consult_symptom_align_choice_agent", SYMPTOM_ALIGN_CHOICE_SYSTEM_PROMPT, SYMPTOM_ALIGN_CHOICE_INSTRUCTION, "symptom_align_choice", SymptomAlignChoiceOutput.class);
    }


    @Override
    public Map<String, Object> apply(OverAllState overallState) {
        ConsultationState state = readSessionState(overallState);
        // 判断当前是否是中断恢复，以及用户是否有重开，取消分诊的意图
        Map<String, Object> controlOutput = resumedControlOutputIfNeeded(overallState, state);
        if (controlOutput != null) {
            return controlOutput;
        }

        // 获取待归一化的症状
        List<ConsultationState.SymptomAlignmentSpan> pending = state.currentCaseContext().getNormalizationPendingSpans();
        // 获取刚刚SymptomAlianAsk节点生成问题的那个归一化症状
        ConsultationState.SymptomAlignmentSpan current = pending.get(0);
        // 获取SymptomAlianAsk刚刚生成的问题
        String question = read(overallState, KEY_WAIT_PROMPT, String.class, null);
        // 解析用户的选择：1）首先通过代码解析   2) 代码解析不成功在通过模型解析
        // TODO resolveSelection(state, readUserMessage(overallState), current, question);
        SymptomSelection selection = null;
        if (selection.type() == SymptomSelectionType.INVALID) {
            // 如果是无效输入且没超过重试上限，则出发中断重新收集用户输入，否则结束分诊流程
            return repeatOrFinalizeInvalidSelection(state, question);
        }
        if (selection.type() == SymptomSelectionType.NONE) {
            // 如果用户没有选择到一个合适的归一化症状,则直接终止分诊流程
            String message = "症状无法安全归一化，本次分诊失败。请线下就医或咨询导诊台。";
            state.currentCaseContext().setSymptomAlignSelectRetryCount(0);
            return cancelActiveCaseWithMessage(state, message, Map.of());
        }
        // 成功的解析除了用户的有效选择，将用户的选择作为归一化症状的结果，保存到CaseContext
        // TODO addResolvedSelection(state, current, selection.selectedSymptom());
        // 重置重试次数
        state.currentCaseContext().setSymptomAlignSelectRetryCount(0);
        // 从待归一化的集合中删除已经成功归一化的这个症状
        // TODO pending.remove(0);
        return output(state, OUTCOME_CONTINUE, null, Map.of());
    }

    public SymptomAlignChoiceOutput judgeSymptomSelection(ConsultationState state,
                                                           String userMessage,
                                                           String questionText) {
        String input = buildSymptomAlignChoiceInput(userMessage, questionText);
        return callStructuredAgent(symptomAlignChoiceAgent,
                input,
                state,
                "symptom_align_choice",
                SymptomAlignChoiceOutput.class);
    }

    private SymptomSelection resolveSelection(ConsultationState state,
                                              String userMessage,
                                              ConsultationState.SymptomAlignmentSpan current,
                                              String question) {
        // 解析用户的选择，先手动解析
        SymptomSelection deterministic = parseSelection(userMessage, current.getCandidateSymptoms());
        if (deterministic.type() != SymptomSelectionType.INVALID) {
            return deterministic;
        }

        // 手动解析不成功，再利用模型来解析
        // TODO judgeSymptomSelection(state, userMessage, question)
        SymptomAlignChoiceOutput outcome = null;
        return toSymptomSelection(outcome, current.getCandidateSymptoms());
    }

    private SymptomSelection toSymptomSelection(SymptomAlignChoiceOutput outcome,
                                                List<String> candidates) {
        if (outcome == null || outcome.getSelectionType() == null) {
            return SymptomSelection.invalid();
        }
        String type = outcome.getSelectionType().trim();
        if (SymptomSelectionType.NONE.name().equals(type)) {
            return SymptomSelection.none();
        }
        if (!SymptomSelectionType.PICK.name().equals(type)) {
            return SymptomSelection.invalid();
        }
        String selected = trimToNull(outcome.getSelectedSymptom());
        if (selected == null) {
            return SymptomSelection.invalid();
        }
        // 为了防止模型幻觉，所以检查下模型返回的结果在不在我们给的候选项中
        for (String candidate : candidates) {
            String candidateText = trimToNull(candidate);
            if (candidateText != null && selected.equals(candidateText)) {
                return SymptomSelection.pick(candidate);
            }
        }
        return SymptomSelection.invalid();
    }

    private Map<String, Object> repeatOrFinalizeInvalidSelection(ConsultationState state,
                                                                 String question) {
        ConsultationState.CaseContext context = state.currentCaseContext();
        int invalidCount = defaultInt(context.getSymptomAlignSelectRetryCount()) + 1;
        context.setSymptomAlignSelectRetryCount(invalidCount);
        if (invalidCount >= SYMPTOM_ALIGN_MAX_INVALID_SELECTIONS) {
            String message = "多次尝试后仍无法确认症状映射，本次分诊失败。请线下就医或咨询导诊台。";
            context.setSymptomAlignSelectRetryCount(0);
            return cancelActiveCaseWithMessage(state, message, Map.of());
        }
        return outputWaitPrompt(
                state,
                NODE_SYMPTOM_ALIGN_SELECT,
                question,
                Map.of());
    }

    private void addResolvedSelection(ConsultationState state,
                                      ConsultationState.SymptomAlignmentSpan pendingSpan,
                                      String selectedSymptom) {
        if (!hasText(selectedSymptom)) {
            return;
        }
        // 保存用户选择的症状
        pendingSpan.setSelectedSymptom(selectedSymptom.trim());
        // 将用户选择的症状作为归一化症状，添加到CaseContext对象中
        addResolvedSymptom(
                state,
                pendingSpan.getRawSymptom(),
                pendingSpan.getQuerySymptom(),
                pendingSpan.getSymptomType(),
                selectedSymptom);
    }

    private SymptomSelection parseSelection(String userMessage, List<String> candidates) {
        String text = trimToNull(userMessage);
        if (text == null) {
            return SymptomSelection.invalid();
        }

        int noneIndex = candidates.size() + 1;
        // 针对单选是否否定
        boolean negativeMeaning = hasNegativeSelectionMeaning(text, noneIndex);
        if (candidates.size() == 1) {
            if (isAffirmativeSelection(text)) {
                return SymptomSelection.pick(candidates.get(0));
            }
            if (negativeMeaning) {
                return SymptomSelection.none();
            }
        }

        // 如果是多选，且否定
        if (isExplicitNoneSelection(text, noneIndex)) {
            return SymptomSelection.none();
        }
        // 如果是多选，但是用户给出的结果是是或者否，则为无效
        if (negativeMeaning) {
            return SymptomSelection.invalid();
        }

        // 匹配选项标号
        Matcher matcher = CANDIDATE_INDEX_PATTERN.matcher(text);
        if (matcher.find()) {
            int index = Integer.parseInt(matcher.group(1)) - 1;
            if (index >= 0 && index < candidates.size()) {
                return SymptomSelection.pick(candidates.get(index));
            }
        }

        // 匹配选项和用户输入看是否相等或者包含
        List<String> matchedCandidates = new ArrayList<>();
        for (String candidate : candidates) {
            String candidateText = trimToNull(candidate);
            if (text.equals(candidateText) || text.contains(candidateText)) {
                matchedCandidates.add(candidate);
            }
        }
        // 如果匹配项只有一个那就是匹配上了
        if (matchedCandidates.size() == 1) {
            return SymptomSelection.pick(matchedCandidates.get(0));
        }
        // 否则手动解析失败
        return SymptomSelection.invalid();
    }

    private boolean isExplicitNoneSelection(String text, int noneIndex) {
        return String.valueOf(noneIndex).equals(text)
                || "none".equals(text)
                || "noneoftheabove".equals(text)
                || "都不是".equals(text)
                || "都不对".equals(text)
                || "以上都不是".equals(text)
                || "dou bushi".equals(text)
                || "doubushi".equals(text);
    }

    private boolean isAffirmativeSelection(String text) {
        return "1".equals(text)
                || "yes".equals(text)
                || "y".equals(text)
                || "是".equals(text)
                || "对".equals(text)
                || "正确".equals(text)
                || "可以".equals(text)
                || "就是".equals(text);
    }

    private boolean hasNegativeSelectionMeaning(String text, int noneIndex) {
        return String.valueOf(noneIndex).equals(text)
                || text.contains("不是")
                || text.contains("不对")
                || text.contains("否")
                || text.contains("没有")
                || text.contains("不可以")
                || text.contains("不符合")
                || text.contains("不匹配")
                || text.contains("none")
                || text.contains("not")
                || "no".equals(text)
                || "n".equals(text);
    }

    private String buildSymptomAlignChoiceInput(String userMessage, String questionText) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("userMessage", defaultText(userMessage));
        input.put("questionText", defaultText(questionText));
        return toJson(input);
    }

    @Data
    @NoArgsConstructor
    public static class SymptomAlignChoiceOutput {
        @JsonPropertyDescription("Selection result. Allowed values: PICK, NONE, INVALID.")
        private String selectionType;
        @JsonPropertyDescription("Exact selected candidate text from questionText when selectionType is PICK; otherwise empty.")
        private String selectedSymptom;
        @JsonPropertyDescription("Brief reason for the selection result.")
        private String reason;
    }

    private record SymptomSelection(SymptomSelectionType type, String selectedSymptom) {
        static SymptomSelection pick(String selectedSymptom) {
            return new SymptomSelection(SymptomSelectionType.PICK, selectedSymptom);
        }

        static SymptomSelection none() {
            return new SymptomSelection(SymptomSelectionType.NONE, null);
        }

        static SymptomSelection invalid() {
            return new SymptomSelection(SymptomSelectionType.INVALID, null);
        }
    }

    private enum SymptomSelectionType {
        PICK,
        NONE,
        INVALID
    }

}
