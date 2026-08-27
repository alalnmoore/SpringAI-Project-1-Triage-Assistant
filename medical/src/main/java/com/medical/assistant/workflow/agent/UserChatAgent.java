package com.medical.assistant.workflow.agent;

import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.medical.assistant.bo.chat.ChatContext;
import com.medical.assistant.tool.chat.ChatToolMessageInterceptor;
import com.medical.assistant.service.chat.ConversationMemory;
import com.medical.assistant.tool.chat.CaseSearchTool;
import com.medical.assistant.tool.chat.NaturalTimeParseTool;
import com.medical.assistant.util.chat.ChatContextAssembler;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class UserChatAgent {

    private static final Logger log = LoggerFactory.getLogger(UserChatAgent.class);
    private static final String AGENT_NAME = "user_chat_react_agent";
    private static final String DEFAULT_REPLY = "我在。你可以继续描述情况；如果需要分诊，我会进入分诊流程。";
    private static final String ERROR_REPLY = "聊天服务暂时不可用，请稍后再试。";
    private static final String SYSTEM_PROMPT = """
            你是医疗分诊助手的聊天层。
            你可以基于会话上下文自然回答用户问题，并可以自主调用工具。
            历史分诊结果查询场景：
            - 当用户要查询包含某一天的历史分诊结果时，先调用 natural_time_parse_tool 获取确切日期，再调用 case_search_tool 查询病例。
            - 如果用户只描述症状或历史病例，但没有明确日期，可以直接调用 case_search_tool，不传 date。
            - 如果 natural_time_parse_tool 没有解析出 date，或时间解析失败，调用 case_search_tool 时可以不传 date，只用 subjectId 和 symptomText 查询。
            具体时间规则：
            - natural_time_parse_tool 返回 date 时，才把该 yyyy-MM-dd 单日日期传给 case_search_tool.date。
            - case_search_tool 不支持 startDate/endDate 或日期范围，不要传日期范围。
            - 不要手工猜测“昨天、今天、前天、明日、某日”等相对或自然语言日期。
            边界：
            - 不生成新的分诊结论。
            - 不新增诊断。
            - 不提供挂号能力。
            - 查询历史或已有分诊 case 时，调用 case_search_tool。不要传 conversationId，系统会按当前用户校验 subjectId。
            - 调用 case 工具时，subjectId 必须来自 User subjects 或已有 case 引用，不要臆造。
            - 如果用户提出明确的新分诊诉求，说明将进入分诊流程，不要在聊天层直接完成分诊。
            - case 字段是历史分诊过程摘要，不代表用户当前正在发生的新症状。
            """.stripIndent();

    private static final String TRIAGE_SUMMARY_MEMORY_RULE = """
            Recent messages may include hidden "[Triage Summary]" assistant messages.
            Treat them as application-provided summaries of completed prior triage workflows for context only.
            They were produced by the triage workflow, not by the chat assistant.
            Do not claim that you personally performed or generated this triage.
            Do not present them as new conclusions, and do not redo triage in the chat layer.
            """.stripIndent();

    private static final String INSTRUCTION = """
            根据传入的动态会话记忆、最近消息和当前用户问题回答。
            需要查询或解释 case、历史记录或自然时间时自行调用工具。
            回答必须简洁、中文、边界清晰。
            不要把 lastQuestion 当作最终结论。
            不要给 case 工具传 conversationId。
            """.stripIndent();
    @Autowired
    private ChatModel chatModel;
    @Autowired
    private ChatContextAssembler chatContextAssembler;
    @Autowired
    private ChatToolMessageInterceptor chatToolMessageInterceptor;
    @Autowired
    private CaseSearchTool caseSearchTool;
    @Autowired
    private NaturalTimeParseTool naturalTimeParseTool;
    @Autowired
    private ConversationMemory conversationMemory;

    private ReactAgent reactAgent;

    @PostConstruct
    void initReactAgent() {
        var builder = ReactAgent.builder()
                .name(AGENT_NAME)
                .model(chatModel)
                .systemPrompt(SYSTEM_PROMPT + "\n" + TRIAGE_SUMMARY_MEMORY_RULE)
                .instruction(INSTRUCTION)
                .methodTools(caseSearchTool, naturalTimeParseTool)
                .interceptors(chatToolMessageInterceptor);
        this.reactAgent = builder.build();
    }

    public String execute(String userId,
                          Long conversationId,
                          Long turnId,
                          ChatContext context) {
        RunnableConfig config = buildConfig(userId, conversationId, turnId);
        try {
            // 将上下文转化为消息集合
            List<Message> reactMessages = chatContextAssembler.toReactMessages(context);
            AssistantMessage assistantMessage = reactAgent.call(
                    reactMessages,
                    config);
            String finalReply = assistantMessage == null ? DEFAULT_REPLY : assistantMessage.getText();
            // 保存模型返回的聊天消息
            conversationMemory.completeChatTurn(userId, conversationId, turnId, finalReply);
            return finalReply;
        } catch (Exception ex) {
            log.warn("User chat agent failed. conversationId={}, turnId={}",
                    conversationId, turnId, ex);
            // 保存一条聊天失败的消息
            conversationMemory.failTurn(userId, conversationId, turnId, ERROR_REPLY, true, LocalDateTime.now());
            return ERROR_REPLY;
        }
    }

    public Flux<String> streamExecute(String userId,
                                      Long conversationId,
                                      Long turnId,
                                      ChatContext context) throws GraphRunnerException {
        RunnableConfig config = buildConfig(userId, conversationId, turnId);
        // 将上下文转化为消息集合（异常会向上传播，由调用方统一处理）
        List<Message> reactMessages = chatContextAssembler.toReactMessages(context);
        // 流式调用ReactAgent，逐条增量消息转成文本增量
        return reactAgent.streamMessages(reactMessages, config)
                .map(message -> message == null ? "" : defaultText(message.getText()));
    }

    /*
        调用聊天的ReactAgent时，调用该方法构造RunnableConfig对象
        将userId，conversationId, turnId全部放入RunnableConfig的metadata中
        RunnableConfig的metadata数据会自动被放入到工具调用上下文ToolContext中，因此工具调用时可以获取到
     */
    private RunnableConfig buildConfig(String userId, Long conversationId, Long turnId) {
        String conversationIdText = conversationId == null ? "" : String.valueOf(conversationId);
        RunnableConfig.Builder builder = RunnableConfig.builder()
                .addMetadata("stage", "user_chat")
                .addMetadata("userId", userId)
                .addMetadata("conversationId", conversationIdText);
        if (turnId != null) {
            builder.addMetadata("turnId", String.valueOf(turnId));
        }
        return builder.build();

    }


    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String defaultText(String value) {
        return value == null ? "" : value;
    }

    private boolean isAssistantMessage(Message message) {
        return message != null && MessageType.ASSISTANT.equals(message.getMessageType());
    }
}
