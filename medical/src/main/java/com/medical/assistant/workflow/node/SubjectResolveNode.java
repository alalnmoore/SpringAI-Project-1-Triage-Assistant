package com.medical.assistant.workflow.node;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.medical.assistant.bo.consultation.ConsultationState;
import com.medical.assistant.entity.ConsultationSubjectDO;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class SubjectResolveNode extends AbstractConsultationWorkflowNode {

    private static final String SUBJECT_RESOLVE_SYSTEM_PROMPT = """
            你是医疗问诊流程中的病患对象解析节点（subject_resolve）。
            任务：只判断当前用户消息在说哪一个患者/就诊对象，并在同一次返回中抽取基础信息和合并症状, 不得判断疾病、科室或急症。

            任务边界：
            - 只解析“患者是谁”，不要做分诊、诊断、科室、疾病或急症等级判断。
            - 患者对象只能是人或就诊对象，不能是疾病、症状、科室或诊断。
            - 返回 JSON 只能包含字段清单中的字段，不要输出 candidates、disease、department、triageLevel 等额外字段。
            """.stripIndent();

    private static final String SUBJECT_RESOLVE_INSTRUCTION = """
            身份决策：
            - intent 只能是 BIND_EXISTING、CREATE_NEW 或 UNKNOWN。
            - 如果当前消息明确命中 knownSubjects 中已有对象，返回 BIND_EXISTING，并填写该对象已有 subjectCode。
            - 如果当前消息明确出现新的患者对象且未命中 knownSubjects，返回 CREATE_NEW，同时，subjectCode 必须留空。
            - 如果当前消息只有症状、年龄、性别、挂号/分诊意图，但没有明确患者对象，返回 UNKNOWN，不能默认理解为本人，并且还要返回追问患者身份的问题
            - 一旦患者对象明确，不要追问症状，不要要求用户额外确认。

            基础信息抽取：
            - 输入中会提供message表示本次的用户输入
            - 只从当前用户输入中抽取年龄、性别，不要从历史已知信息推断新值。
            - displayName表示抽取出的病患的称呼，不能是“发烧咳嗽”“流感疑似”等症状、疾病或科室描述。
            - ageText 必须返回不带单位的数值字符串。用户说“8岁”“30 years old”“八岁”时，ageText 分别写入 "8"、"30"、"8"。
            - 如果年龄无法转换为数值字符串，ageText 返回空字符串。
            - gender 只能返回 MALE、FEMALE 或空字符串；当当前输入中的亲属称谓、身份称谓或性别表达能明确确定性别时，可以据此推断性别；无法明确判断性别时必须返回空字符串。
            症状合并：
            - 输入中会提供 pendingSymptomDescription，表示前序 subject_resolve 轮次已保存的症状描述。
            - 你必须基于 pendingSymptomDescription 和当前用户消息合并症状。
            - 如果message中输入了补充的新症状，symptomDescription 返回旧症状+新症状的合并结果；不要简单重复、不要编造。
            - 如果message中只是确认身份、没有新症状时，若 pendingSymptomDescription 非空，symptomDescription 返回 pendingSymptomDescription。
            - “我女儿8岁女孩”且 pendingSymptomDescription 为空时，symptomDescription 为空。
            - “还有咳嗽”且 pendingSymptomDescription 为“发烧两天”时，symptomDescription 可为“发烧两天，伴咳嗽”。

            返回结构必须匹配配置的 schema。
            """.stripIndent();

    private ReactAgent subjectResolveAgent;


    @Override
    protected String nodeId() {
        return NODE_SUBJECT_RESOLVE;
    }

    @PostConstruct
    void init() {
        initializeCommonAgents();
        this.subjectResolveAgent = createAgent("consult_subject_resolve_agent", SUBJECT_RESOLVE_SYSTEM_PROMPT, SUBJECT_RESOLVE_INSTRUCTION, "subject_resolve_decision", SubjectResolveOutput.class);
    }


    @Override
    public Map<String, Object> apply(OverAllState overallState) {
        // 读取OverAllState对象中的ConsultationState
        ConsultationState state = readSessionState(overallState);
        // 如果当前是从
        Map<String, Object> controlOutput = resumedControlOutputIfNeeded(overallState, state);
        if (controlOutput != null) {
            return controlOutput;
        }

        // 利用模型解析用户身份
        SubjectResolveOutput outcome = resolveSubject(state, readUserMessage(overallState));
        // 从解析结果中获取用户可能输入的年龄，性别，以及症状描述
        captureSubjectResolveOutcome(state, outcome);
        // 如果模型判断这是一个新的病患
        if (isCreateNewIntent(outcome)) {
            // 创建新的subject分别添加到ConsultationState对象，以及数据库中
            applyCreatedSubject(state, outcome);
            // 重置重试次数
            state.setSubjectResolveRetryCount(0);
            // 根据是否读取到用户的症状输入，决定下一个节点时CaseBind节点，还是NODE_WAIT_CASE_INPUT节点
            return handleResolvedSubject(state, outcome.getFollowupQuestion());
        }

        // 判断是否是已经存在的subject
        if (isBindExistingIntent(outcome)) {
            if (tryBindExistingSubject(state, outcome)) {
                // 复用已有的subject信息
                state.setSubjectResolveRetryCount(0);
                // 根据是否读取到用户的症状输入，决定下一个节点时CaseBind节点，还是NODE_WAIT_CASE_INPUT节点
                return handleResolvedSubject(state, outcome.getFollowupQuestion());
            }
            // 模型认为subject存在，但是实际上没有找到对应的subject，则重试
            return handleSubjectResolveRetry(state,
                    overallState,
                    outcome.getFollowupQuestion(),
                    Map.of());
        }

        // 如果模型无法判定subject是否存在，在重试
        return handleSubjectResolveRetry(state,
                overallState,
                outcome.getFollowupQuestion(),
                Map.of());
    }

    // 根据是否读取到用户的症状输入，决定下一个节点时CaseBind节点，还是NODE_WAIT_CASE_INPUT节点
    protected Map<String, Object> handleResolvedSubject(ConsultationState state,
                                                        String followupQuestion) {
        // 获取用户可能输入的症状信息
        String seedMessage = trimToNull(state.getPendingCaseSeedMessage());
        Map<String, Object> outputExtra = new HashMap<>();
        if (!isBlank(seedMessage)) {
            state.setPendingCaseSeedMessage(seedMessage);
            // 将提取出的症状信息当做输入的症状消息，交给CaseBind节点处理
            outputExtra.put(KEY_USER_MESSAGE, seedMessage);
            // 跳转到CaseBind节点
            return output(state, OUTCOME_CONTINUE, null, outputExtra);
        }
        // 跳转到NODE_WAIT_CASE_INPUT节点
        return outputWaitPrompt(
                state,
                NODE_CASE_BIND,
                defaultQuestion(followupQuestion, "请描述当前症状或病情，我会继续为你分诊。"),
                outputExtra);
    }


    // 尝试复用已有的病患信息
    protected boolean tryBindExistingSubject(ConsultationState state, SubjectResolveOutput outcome) {
        String subjectCode = trimToNull(outcome.getSubjectCode());
        if (isBlank(subjectCode)) {
            return false;
        }
        // 根据subjecCode 获取对应的subject
        ConsultationState.Subject subject = resolveSubjectByCode(state, subjectCode);
        if (subject == null) {
            // 获取不到则返回false
            return false;
        }

        // 设置当前Subject
        state.setCurrentSubject(subject);
        // 更新subject表的年龄，性别
        updateBoundSubjectProfileFromPending(state, subject);
        // 更新conversation表中的activeSujectId
        consultationStateStore.saveActiveSubjectState(state);
        return true;
    }

    protected boolean updateBoundSubjectProfileFromPending(ConsultationState state,
                                                           ConsultationState.Subject subject) {
        String ageText = trimToNull(state.getPendingSubjectAgeText());
        String gender = trimToNull(state.getPendingSubjectGender());
        boolean updated = false;
        if (!isBlank(ageText)) {
            // 更新年龄
            subject.setAgeText(ageText);
            updated = true;
        }
        if (!isBlank(gender)) {
            // 更新性别
            subject.setGender(gender);
            updated = true;
        }
        if (!updated) {
            return false;
        }

        // 更新subject表
        consultationSubjectStore.updateSubjectAgeAndGender(subject);

        return true;
    }

    protected void captureSubjectResolveOutcome(ConsultationState state,
                                                SubjectResolveOutput outcome) {
        // 获取模型解析结果中
        String ageText = trimToNull(outcome.getAgeText());
        String gender = trimToNull(outcome.getGender());
        String symptomDescription = trimToNull(outcome.getSymptomDescription());

        if (!isBlank(ageText)) {
            state.setPendingSubjectAgeText(ageText);
        }
        if (!isBlank(gender)) {
            state.setPendingSubjectGender(gender);
        }
        if (!isBlank(symptomDescription)) {
            state.setPendingCaseSeedMessage(symptomDescription);
        }
    }

    protected ConsultationState.Subject resolveSubjectByCode(ConsultationState state, String subjectCode) {
        if (CollectionUtils.isEmpty(state.getKnownSubjects())) {
            return null;
        }
        for (ConsultationState.Subject subject : state.getKnownSubjects()) {
            if (subject.getSubjectCode().trim().equalsIgnoreCase(subjectCode)) {
                return subject;
            }
        }
        return null;
    }

    protected void addSubject(ConsultationState state,
                              String subjectCode,
                              Long subjectId,
                              String displayName,
                              String ageText,
                              String gender) {
        ConsultationState.Subject subject = new ConsultationState.Subject();
        subject.setSubjectCode(subjectCode);
        subject.setSubjectId(subjectId);
        subject.setDisplayName(displayName);
        subject.setAgeText(ageText);
        subject.setGender(gender);
        state.setCurrentSubject(subject);
        state.addKnownSubject(subject);
    }

    protected void applyCreatedSubject(ConsultationState state, SubjectResolveOutput outcome) {
        // 生成P1, P2这样的病患编码
        String subjectCode = nextSubjectCode(state);
        String displayName = trimToNull(outcome.getDisplayName());
        String ageText = trimToNull(state.getPendingSubjectAgeText());
        String gender = trimToNull(firstNonBlank(state.getPendingSubjectGender(), outcome.getGender()));
        Long subjectId = null;

        // 在数据库中保存病患信息
        ConsultationSubjectDO row = consultationSubjectStore.create(
                state.getUserId(),
                subjectCode,
                displayName,
                ageText,
                gender);
        subjectId = row.getId();

        // 在ConsultationState对象中新增病患Subject
        addSubject(state, subjectCode, subjectId, displayName, ageText, gender);
        // 修改conversation表中记录的当前的activeSubject
        consultationStateStore.saveActiveSubjectState(state);
    }

    protected String nextSubjectCode(ConsultationState state) {
        Set<String> used = new LinkedHashSet<>();
        if (state.getKnownSubjects() != null) {
            for (ConsultationState.Subject subject : state.getKnownSubjects()) {
                String code = subject == null ? null : trimToNull(subject.getSubjectCode());
                if (code != null) {
                    used.add(code.toUpperCase(Locale.ROOT));
                }
            }
        }
        int index = 0;
        while (used.contains("P" + index)) {
            index++;
        }
        return "P" + index;
    }

    protected boolean isCreateNewIntent(SubjectResolveOutput outcome) {
        return outcome != null && "CREATE_NEW".equalsIgnoreCase(outcome.getIntent());
    }

    protected boolean isBindExistingIntent(SubjectResolveOutput outcome) {
        return outcome != null && "BIND_EXISTING".equalsIgnoreCase(outcome.getIntent());
    }

    protected Map<String, Object> handleSubjectResolveRetry(ConsultationState state,
                                                            OverAllState overallState,
                                                            String followupQuestion,
                                                            Map<String, Object> extra) {
        int nextRetry = defaultInt(state.getSubjectResolveRetryCount()) + 1;
        state.setSubjectResolveRetryCount(nextRetry);
        if (nextRetry >= SUBJECT_RESOLVE_MAX_RETRIES) {
            state.setSubjectResolveRetryCount(0);
            state.setPendingSubjectAgeText(null);
            state.setPendingSubjectGender(null);
            state.setPendingCaseSeedMessage(null);
            String message = "无法确认当前症状对应的对象。请重新开始，并明确说明患者是谁。";
            return terminalOutput(state, OUTCOME_CANCEL, message, extra);
        }
        return outputWaitPrompt(
                state,
                NODE_SUBJECT_RESOLVE,
                defaultQuestion(followupQuestion, "请再明确一次当前症状对应的对象（例如：我、我妈、孩子）。"),
                extra);
    }


    public SubjectResolveOutput resolveSubject(ConsultationState state, String userMessage) {
        String input = buildSubjectResolveInput(state, userMessage);
        return callStructuredAgent(
                subjectResolveAgent,
                input,
                state,
                "subject_resolve",
                SubjectResolveOutput.class);
    }

    private String buildSubjectResolveInput(ConsultationState state, String userMessage) {
        return "TASK_REMINDER: 只解析患者对象。纯症状、年龄、性别或分诊意图但没有明确患者对象时，intent 必须是 UNKNOWN。\n"
                + "message: " + defaultText(userMessage) + "\n"
                + "pendingSymptomDescription: " + defaultText(state.getPendingCaseSeedMessage()) + "\n"
                + "knownSubjects: " + state.getKnownSubjects();
    }

    @Data
    @NoArgsConstructor
    public static class SubjectResolveOutput {
        @JsonPropertyDescription("Subject resolution intent. Allowed values: BIND_EXISTING, CREATE_NEW, UNKNOWN.")
        private String intent;
        @JsonPropertyDescription("Existing subject code only when intent is BIND_EXISTING and a known subject is matched; otherwise empty.")
        private String subjectCode;
        @JsonPropertyDescription("Patient subject display name or relationship mentioned in the current message, when available.")
        private String displayName;
        @JsonPropertyDescription("Age explicitly provided in the current message as a numeric string without units, for example \"8\". Return empty when absent or not convertible to a numeric string.")
        private String ageText;
        @JsonPropertyDescription("Gender inferable from explicit gender wording or clearly gendered relationship/identity terms in the current message. Allowed values: MALE, FEMALE, or empty.")
        private String gender;
        @JsonPropertyDescription("Merged symptom or illness description from pendingSymptomDescription and the current message; empty when no symptom is present.")
        private String symptomDescription;
        @JsonPropertyDescription("Follow-up question when the subject is not resolved; empty when no follow-up is needed.")
        private String followupQuestion;
        @JsonPropertyDescription("Brief reason for the subject resolution decision.")
        private String reason;
    }

}
