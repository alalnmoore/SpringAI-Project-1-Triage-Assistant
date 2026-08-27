package com.medical.assistant.workflow.agent;

import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.checkpoint.BaseCheckpointSaver;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.medical.assistant.bo.chat.IntentRouteDecision;
import com.medical.assistant.bo.chat.IntentType;
import com.networknt.schema.utils.StringUtils;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class LlmReactRouterAgent implements RouterAgent {

    private static final String AGENT_NAME = "medical_router_agent";

    private static final String ROUTER_SYSTEM_PROMPT = """
            你是医疗分诊助手的入口路由器。
            你只判断是否需要启动新的分诊 workflow，不回答医学问题。
            路由必须保守：只有用户明确表达当前症状分诊诉求时，才进入 CONSULTATION。
            """.stripIndent();

    private static final String ROUTER_INSTRUCTION = """
            任务：把用户输入严格分为且仅分为一个意图：
            - CONSULTATION：启动新的分诊 workflow。
            - CHAT：普通聊天、分诊结果追问、历史 case 查询、说明/解释类问题。

            CONSULTATION 仅在用户明确描述当前症状，并要求判断是否急诊、看什么科、帮忙分诊、评估就诊级别时使用。
            示例：孩子发烧咳嗽帮我看看要不要急诊；我胸痛应该挂什么科；帮我做个分诊。

            以下必须归为 CHAT：
            - 为什么刚才建议急诊？
            - 上次我孩子发烧查到什么科？
            - 你好、解释、闲聊、追问已有结果。

            返回结构必须匹配配置的 schema。
            """.stripIndent();

    @Autowired
    private ChatModel chatModel;

    private ReactAgent reactAgent;

    @PostConstruct
    void init() {
        var builder = ReactAgent.builder()
                .name(AGENT_NAME)
                .model(chatModel)
                .systemPrompt(ROUTER_SYSTEM_PROMPT)
                .instruction(ROUTER_INSTRUCTION)
                .outputType(RouterOutput.class);
        this.reactAgent = builder.build();
        log.info("LlmReactRouterAgent initialized in consultation-or-chat mode.");
    }

    @Override
    public IntentRouteDecision route(String message) {
        try {
            // 调用模型，根据用户输入的消息判断用户的意图
            AssistantMessage assistantMessage = reactAgent.call(message, buildConfig());
            // 解析模型返回的结果
            RouterOutput output = parseOutput(assistantMessage.getText());
            // 根据模型返回的意图名称获取对应的枚举值
            IntentType intent = IntentType.valueOf(output.getIntent().trim().toUpperCase());
            if (intent == null) {
                log.warn("Router model returned unsupported intent. intent={}, messagePreview={}",
                        output.getIntent(), preview(message));
                // 模型返回的意图不正确
                return new IntentRouteDecision(IntentType.CHAT, "router fallback: unsupported intent");
            }
            // 否则, 说明识别出了正确的意图，获取判断意图的原因
            String reason = StringUtils.isBlank(output.getReason()) ? "llm route" : output.getReason();
            // 返回意图识别结果
            return new IntentRouteDecision(intent, reason);
        } catch (Exception ex) {
            log.warn("LlmReactRouterAgent failed to route intent. fallback to CHAT. messagePreview={}, errorType={}, error={}",
                    preview(message), ex.getClass().getSimpleName(), ex.getMessage());
            // 返回意图识别失败的结果
            return new IntentRouteDecision(IntentType.CHAT, "router fallback: route failed");
        }
    }

    private RouterOutput parseOutput(String raw) {
        return new BeanOutputConverter<>(RouterOutput.class).convert(raw == null ? "" : raw);
    }

    private String preview(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String normalized = text.replaceAll("\\s+", " ").trim();
        return normalized.length() <= 80 ? normalized : normalized.substring(0, 80);
    }

    /*
        调用路由ReactAgent时，构造RunnableConfig对象。
        路由只需要获取模型对单条消息的意图判定结果，不需要跨轮次状态。
     */
    private RunnableConfig buildConfig() {
        return RunnableConfig.builder().build();
    }

    @Data
    @NoArgsConstructor
    public static class RouterOutput {
        @JsonPropertyDescription("Route intent for the user message. Allowed values: CONSULTATION, CHAT.")
        private String intent;
        @JsonPropertyDescription("Brief reason for the selected route.")
        private String reason;
    }
}
