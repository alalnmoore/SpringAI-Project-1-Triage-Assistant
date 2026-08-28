package com.medical.assistant.workflow;

import com.alibaba.cloud.ai.graph.CompileConfig;
import com.alibaba.cloud.ai.graph.KeyStrategy;
import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.action.*;
import com.alibaba.cloud.ai.graph.agent.flow.agent.FlowAgent;
import com.alibaba.cloud.ai.graph.agent.flow.builder.FlowGraphBuilder;
import com.alibaba.cloud.ai.graph.checkpoint.BaseCheckpointSaver;
import com.alibaba.cloud.ai.graph.checkpoint.config.SaverConfig;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import com.medical.assistant.bo.consultation.ConsultationState;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

@Component
public class MedicalTriageWorkflow extends FlowAgent {

    public static final String KEY_SESSION_STATE = "consultation_session_state";
    public static final String KEY_USER_MESSAGE = "userMessage";
    public static final String KEY_FLOW_OUTCOME = "flow_outcome";
    public static final String KEY_RESPONSE_MESSAGE = "response_message";
    public static final String KEY_HUMAN_RESUME = "human_resume";
    public static final String KEY_WAIT_PROMPT = "wait_prompt";

    public static final String OUTCOME_CONTINUE = "CONTINUE";
    public static final String OUTCOME_FOLLOWUP = "FOLLOWUP";
    public static final String OUTCOME_FINALIZE = "FINALIZE";
    public static final String OUTCOME_CANCEL = "CANCEL";
    public static final String OUTCOME_ERROR = "ERROR";

    public static final String NODE_SUBJECT_RESOLVE = "subject_resolve";
    public static final String NODE_CASE_BIND = "case_bind";
    public static final String NODE_WAIT_SUBJECT_INPUT = "wait_subject_input";
    public static final String NODE_WAIT_CASE_INPUT = "wait_case_input";
    public static final String NODE_WAIT_SLOT_INPUT = "wait_slot_input";
    public static final String NODE_WAIT_SYMPTOM_ALIGN_SELECTION = "wait_symptom_align_selection";
    private static final String NODE_SLOT_EXTRACT = "slot_extract";
    private static final String NODE_SLOT_PLAN = "slot_plan";
    private static final String NODE_SLOT_ASK = "slot_ask";
    private static final String NODE_SYMPTOM_ALIGN_PREPARE = "symptom_align_prepare";
    private static final String NODE_SYMPTOM_ALIGN_ASK = "symptom_align_ask";
    private static final String NODE_SYMPTOM_ALIGN_SELECT = "symptom_align_select";
    private static final String NODE_EMERGENCY_ASSESS = "emergency_assess";
    private static final String NODE_RETRIEVE_EVIDENCE = "retrieve_evidence";
    private static final String NODE_COMPOSE_ANSWER = "compose_answer";
    public static final String SLOT_PHASE_RAW = "RAW";

    private final NodeAction subjectResolveNode;
    private final NodeAction caseBindNode;
    private final NodeAction slotExtractNode;
    private final NodeAction slotPlanNode;
    private final NodeAction slotAskNode;
    private final NodeAction symptomAlignPrepareNode;
    private final NodeAction symptomAlignAskNode;
    private final NodeAction symptomAlignSelectNode;
    private final NodeAction emergencyAssessNode;
    private final NodeAction retrieveEvidenceNode;
    private final NodeAction composeAnswerNode;

    @Autowired
    MedicalTriageWorkflow(ObjectProvider<BaseCheckpointSaver> checkpointSaverProvider,
                          NodeAction subjectResolveNode,
                          NodeAction caseBindNode,
                          NodeAction slotExtractNode,
                          NodeAction slotPlanNode,
                          NodeAction slotAskNode,
                          NodeAction symptomAlignPrepareNode,
                          NodeAction symptomAlignAskNode,
                          NodeAction symptomAlignSelectNode,
                          NodeAction emergencyAssessNode,
                          NodeAction retrieveEvidenceNode,
                          NodeAction composeAnswerNode) {
        super(
                "consultation_workflow_flow_agent",
                "Consultation workflow graph based on outputKey contracts.",
                buildCompileConfig(checkpointSaverProvider.getIfAvailable()),
                List.of());
        this.subjectResolveNode = subjectResolveNode;
        this.caseBindNode = caseBindNode;
        this.slotExtractNode = slotExtractNode;
        this.slotPlanNode = slotPlanNode;
        this.slotAskNode = slotAskNode;
        this.symptomAlignPrepareNode = symptomAlignPrepareNode;
        this.symptomAlignAskNode = symptomAlignAskNode;
        this.symptomAlignSelectNode = symptomAlignSelectNode;
        this.emergencyAssessNode = emergencyAssessNode;
        this.retrieveEvidenceNode = retrieveEvidenceNode;
        this.composeAnswerNode = composeAnswerNode;
    }

    public Flux<NodeOutput> stream(Map<String, Object> input, RunnableConfig config) {
        return getAndCompileGraph().stream(input, config);
    }



    @Override
    protected StateGraph buildSpecificGraph(FlowGraphBuilder.FlowGraphConfig flowGraphConfig) throws GraphStateException {
        // 提前注册OverAllState对象中所要使用的两个key,
        // 只有提前声明了在中断恢复的时候才能从恢复后的OverAllState对象中读取到这些key在中断之前的值
        StateGraph graph = new StateGraph(() -> Map.of(
                KEY_SESSION_STATE, KeyStrategy.REPLACE,
                KEY_WAIT_PROMPT, KeyStrategy.REPLACE));
        // 确认病患身份节点
        graph.addNode(NODE_SUBJECT_RESOLVE, AsyncNodeAction.node_async(subjectResolveNode::apply));
        // 绑定病患症状节点
        graph.addNode(NODE_CASE_BIND, AsyncNodeAction.node_async(caseBindNode::apply));
        // 抽取症状槽节点
        graph.addNode(NODE_SLOT_EXTRACT, AsyncNodeAction.node_async(slotExtractNode::apply));
        // 指定症状抽取计划节点
        graph.addNode(NODE_SLOT_PLAN, AsyncNodeAction.node_async(slotPlanNode::apply));
        // 生成症状抽取问题节点
        graph.addNode(NODE_SLOT_ASK, AsyncNodeAction.node_async(slotAskNode::apply));
        // 症状归一化准备节点
        graph.addNode(NODE_SYMPTOM_ALIGN_PREPARE, AsyncNodeAction.node_async(symptomAlignPrepareNode::apply));
        // 症状归一化问题节点
        graph.addNode(NODE_SYMPTOM_ALIGN_ASK, AsyncNodeAction.node_async(symptomAlignAskNode::apply));
        // 症状归一化选择节点
        graph.addNode(NODE_SYMPTOM_ALIGN_SELECT, AsyncNodeAction.node_async(symptomAlignSelectNode::apply));
        // 症状归一化急症评估节点
        graph.addNode(NODE_EMERGENCY_ASSESS, AsyncNodeAction.node_async(emergencyAssessNode::apply));
        // 知识图谱证据检索节点
        graph.addNode(NODE_RETRIEVE_EVIDENCE, AsyncNodeAction.node_async(retrieveEvidenceNode::apply));
        // 最终答案生成节点
        graph.addNode(NODE_COMPOSE_ANSWER, AsyncNodeAction.node_async(composeAnswerNode::apply));

        // 中断节点：等待输入有效的用户身份
        graph.addNode(NODE_WAIT_SUBJECT_INPUT, new ConsultationWaitNodeAction());
        // 中断节点：等待用户输入有效症状
        graph.addNode(NODE_WAIT_CASE_INPUT, new ConsultationWaitNodeAction());
        // 中断节点：等待用户输入有效的症状槽
        graph.addNode(NODE_WAIT_SLOT_INPUT, new ConsultationWaitNodeAction());
        // 中断节点：等待用户选择有效的归一化症状选项
        graph.addNode(NODE_WAIT_SYMPTOM_ALIGN_SELECTION, new ConsultationWaitNodeAction());

        graph.addEdge(StateGraph.START, NODE_SUBJECT_RESOLVE);
        graph.addEdge(NODE_WAIT_SUBJECT_INPUT, NODE_SUBJECT_RESOLVE);
        graph.addEdge(NODE_WAIT_CASE_INPUT, NODE_CASE_BIND);

        // subject_resolve 的条件边：
        //   CONTINUE → case_bind（身份确认且有症状）
        //   FOLLOWUP + 无activeSubjectId → wait_subject_input（身份不明确，追问身份）
        //   FOLLOWUP + 有activeSubjectId → wait_case_input（身份确认但无症状，追问症状）
        //   CANCEL → END
        graph.addConditionalEdges(
                NODE_SUBJECT_RESOLVE,
                AsyncEdgeAction.edge_async(overallState -> {
                    String outcome = read(overallState, KEY_FLOW_OUTCOME, String.class, OUTCOME_CONTINUE);
                    if (OUTCOME_CANCEL.equals(outcome)) {
                        return StateGraph.END;
                    }
                    if (OUTCOME_CONTINUE.equals(outcome)) {
                        return NODE_CASE_BIND;
                    }
                    // FOLLOWUP：根据是否已确认身份分叉
                    ConsultationState state = resolveSessionState(overallState);
                    if (state != null && state.getActiveSubjectId() != null) {
                        return NODE_WAIT_CASE_INPUT;
                    }
                    return NODE_WAIT_SUBJECT_INPUT;
                }),
                Map.of(
                        NODE_CASE_BIND, NODE_CASE_BIND,
                        NODE_WAIT_SUBJECT_INPUT, NODE_WAIT_SUBJECT_INPUT,
                        NODE_WAIT_CASE_INPUT, NODE_WAIT_CASE_INPUT,
                        StateGraph.END, StateGraph.END
                )
        );

        // case_bind 的条件边：
        //   CONTINUE → slot_extract（症状有效，病例创建成功）
        //   FOLLOWUP → wait_case_input（症状不足，继续追问）
        //   CANCEL → END（超出重试次数）
        graph.addConditionalEdges(
                NODE_CASE_BIND,
                AsyncEdgeAction.edge_async(overallState -> {
                    String outcome = read(overallState, KEY_FLOW_OUTCOME, String.class, OUTCOME_CONTINUE);
                    if (OUTCOME_CANCEL.equals(outcome)) {
                        return StateGraph.END;
                    }
                    if (OUTCOME_FOLLOWUP.equals(outcome)) {
                        return NODE_WAIT_CASE_INPUT;
                    }
                    return NODE_SLOT_EXTRACT;
                }),
                Map.of(
                        NODE_SLOT_EXTRACT, NODE_SLOT_EXTRACT,
                        NODE_WAIT_CASE_INPUT, NODE_WAIT_CASE_INPUT,
                        StateGraph.END, StateGraph.END
                )
        );

        // wait_slot_input → slot_extract（用户回答追问后恢复抽取）
        graph.addEdge(NODE_WAIT_SLOT_INPUT, NODE_SLOT_EXTRACT);

        // slot_extract 的条件边：
        //   CANCEL → END（中断恢复时用户取消分诊）
        //   其余 → slot_plan（继续规划下一步追问或进入归一化）
        graph.addConditionalEdges(
                NODE_SLOT_EXTRACT,
                AsyncEdgeAction.edge_async(overallState -> {
                    String outcome = read(overallState, KEY_FLOW_OUTCOME, String.class, OUTCOME_CONTINUE);
                    if (OUTCOME_CANCEL.equals(outcome)) {
                        return StateGraph.END;
                    }
                    return NODE_SLOT_PLAN;
                }),
                Map.of(
                        NODE_SLOT_PLAN, NODE_SLOT_PLAN,
                        StateGraph.END, StateGraph.END
                )
        );

        // slot_plan 的条件边：
        //   CONTINUE → slot_ask（还有需要追问的 slot）
        //   FINALIZE → symptom_align_prepare（slot 收集完毕，进入归一化）
        //   CANCEL → END（超出轮次或异常终止）
        graph.addConditionalEdges(
                NODE_SLOT_PLAN,
                AsyncEdgeAction.edge_async(overallState -> {
                    String outcome = read(overallState, KEY_FLOW_OUTCOME, String.class, OUTCOME_CONTINUE);
                    if (OUTCOME_CANCEL.equals(outcome)) {
                        return StateGraph.END;
                    }
                    if (OUTCOME_FINALIZE.equals(outcome)) {
                        return NODE_SYMPTOM_ALIGN_PREPARE;
                    }
                    return NODE_SLOT_ASK;
                }),
                Map.of(
                        NODE_SLOT_ASK, NODE_SLOT_ASK,
                        NODE_SYMPTOM_ALIGN_PREPARE, NODE_SYMPTOM_ALIGN_PREPARE,
                        StateGraph.END, StateGraph.END
                )
        );

        // slot_ask 的条件边：
        //   FOLLOWUP → wait_slot_input（生成追问后中断等待用户回答）
        //   CONTINUE → symptom_align_prepare（追问完毕，直接进入归一化）
        //   CANCEL → END
        graph.addConditionalEdges(
                NODE_SLOT_ASK,
                AsyncEdgeAction.edge_async(overallState -> {
                    String outcome = read(overallState, KEY_FLOW_OUTCOME, String.class, OUTCOME_FOLLOWUP);
                    if (OUTCOME_CANCEL.equals(outcome)) {
                        return StateGraph.END;
                    }
                    if (OUTCOME_CONTINUE.equals(outcome)) {
                        return NODE_SYMPTOM_ALIGN_PREPARE;
                    }
                    return NODE_WAIT_SLOT_INPUT;
                }),
                Map.of(
                        NODE_WAIT_SLOT_INPUT, NODE_WAIT_SLOT_INPUT,
                        NODE_SYMPTOM_ALIGN_PREPARE, NODE_SYMPTOM_ALIGN_PREPARE,
                        StateGraph.END, StateGraph.END
                )
        );

        return graph;
    }

    private final class ConsultationWaitNodeAction implements AsyncNodeActionWithConfig, InterruptableAction {

        @Override
        public CompletableFuture<Map<String, Object>> apply(OverAllState state, RunnableConfig config) {
            Map<String, Object> output = new java.util.HashMap<>();
            output.put(KEY_FLOW_OUTCOME, OUTCOME_CONTINUE);
            output.put(KEY_HUMAN_RESUME, true);
            return CompletableFuture.completedFuture(output);
        }

        @Override
        public Optional<InterruptionMetadata> interrupt(String currentNodeId,
                                                        OverAllState state,
                                                        RunnableConfig config) {
            if (consumeTriageResumePending(config)) {
                return Optional.empty();
            }
            return Optional.of(InterruptionMetadata.builder(currentNodeId, state).build());
        }
    }

    /**
     *   删除RunnableConfig对象中的中断恢复标记
     */
    private boolean consumeTriageResumePending(RunnableConfig config) {
        return config.metadata()
                .map(metadata -> metadata.remove(RunnableConfig.HUMAN_FEEDBACK_METADATA_KEY) != null)
                .orElse(false);
    }

    private <T> T read(OverAllState overallState, String key, Class<T> clazz, T defaultValue) {
        return overallState.value(key, clazz).orElse(defaultValue);
    }

    private static CompileConfig buildCompileConfig(BaseCheckpointSaver saver) {
        CompileConfig.Builder builder = CompileConfig.builder();
        if (saver != null) {
            builder.saverConfig(SaverConfig.builder().register(saver).build());
        }
        return builder.build();
    }

    public ConsultationState resolveSessionState(OverAllState overallState) {
        return read(overallState, KEY_SESSION_STATE, ConsultationState.class, null);
    }

    public String resolveOutcome(OverAllState overallState) {
        return read(overallState, KEY_FLOW_OUTCOME, String.class, OUTCOME_CONTINUE);
    }

    public String resolveMessage(OverAllState overallState) {
        return read(overallState, KEY_RESPONSE_MESSAGE, String.class, null);
    }

    public String resolveWaitPrompt(OverAllState overallState) {
        return read(overallState, KEY_WAIT_PROMPT, String.class, null);
    }
}
