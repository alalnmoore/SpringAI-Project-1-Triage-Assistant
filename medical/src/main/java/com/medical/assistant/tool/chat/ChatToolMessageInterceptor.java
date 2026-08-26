package com.medical.assistant.tool.chat;

import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallHandler;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallRequest;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallResponse;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolInterceptor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medical.assistant.constant.ConversationMessageRole;
import com.medical.assistant.entity.ConversationMessageDO;
import com.medical.assistant.mapper.ConversationMessageMapper;
import com.medical.assistant.store.consultation.ConsultationSubjectStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Component
public class ChatToolMessageInterceptor extends ToolInterceptor {

    private static final Logger log = LoggerFactory.getLogger(ChatToolMessageInterceptor.class);
    private static final Set<String> CONTEXT_TOOL_NAMES = Set.of("case_search_tool");

    private final ConversationMessageMapper messageMapper;
    private final ConsultationSubjectStore subjectStore;
    private final ObjectMapper objectMapper;

    public ChatToolMessageInterceptor(ConversationMessageMapper messageMapper,
                                      ConsultationSubjectStore subjectStore,
                                      ObjectMapper objectMapper) {
        this.messageMapper = messageMapper;
        this.subjectStore = subjectStore;
        this.objectMapper = objectMapper;
    }

    @Override
    public ToolCallResponse interceptToolCall(ToolCallRequest request, ToolCallHandler handler) {
        // TODO 校验工具调用请求secureCaseToolRequest(request);
        Boolean isSecure = null;
        if (!isSecure) {
            // 如果不是安全的工具调用则返回失败的响应
            ToolCallResponse response = failedToolResponse(request);
            // 保存这条失败的工具调用消息
            // TODO persistToolResultSummaryQuietly(request, response);
            return response;
        }

        // 正常调用工具执行
        ToolCallResponse response = handler.call(request);
        // 保存成功的工具调用消息
        // TODO persistToolResultSummaryQuietly(request, response);
        return response;
    }

    @Override
    public String getName() {
        return "chat_tool_message_interceptor";
    }

    private boolean secureCaseToolRequest(ToolCallRequest request) {
        // 判断是不是要拦截的目标工具调用
        if (!CONTEXT_TOOL_NAMES.contains(request.getToolName())) {
            return true;
        }
        // 读取工具调用上下文中是否有userId
        String userId = readFromContext(request.getContext(), "userId", "");
        if (!hasText(userId)) {
            // 没有则不对
            return false;
        }
        // 将包含工具调用参数的json字符串转化为Map, 其中key为参数名称，value为参数值
        Map<String, Object> arguments = readArgumentMap(request.getArguments());
        // 获取参数中的subjectId
        Long subjectId = parseLong(text(arguments.get("subjectId")));
        // 判断subjectId这个参数是否正确
        if (subjectId == null || !subjectStore.existsActiveSubject(userId, subjectId)) {
            return false;
        }

        // 分别从请求上下文中获取conversationId, turnId
        Long conversationId = readLongFromContext(request.getContext(), "conversationId", null);
        Long turnId = readLongFromContext(request.getContext(), "turnId", null);
        if (conversationId == null || turnId == null) {
            // 至少缺少一个，则认为无法安全的调用工具
            log.warn("need conversationId turnId: conversationId={}, turnId={}",
                    conversationId, turnId);
            return false;
        }

        // 可以安全的调用
        return true;
    }

    // 构造工具调用失败的响应
    private ToolCallResponse failedToolResponse(ToolCallRequest request) {
        String result;
        try {
            result = objectMapper.writeValueAsString(Map.of(
                    "found", false,
                    "summary", "Case tool validation failed."));
        } catch (Exception ex) {
            result = "{\"found\":false,\"summary\":\"Case tool validation failed.\"}";
        }
        return ToolCallResponse.builder()
                .toolName(request == null ? "" : request.getToolName())
                .toolCallId(request == null ? "" : request.getToolCallId())
                .status("FAILED")
                .content(result)
                .build();
    }

    private void persistToolResultSummaryQuietly(ToolCallRequest request, ToolCallResponse response) {
        try {
            // 分别读取conversationId，turnId代码走到这里就一定能读取到，因为前面校验过了
            Long conversationId = readLongFromContext(request.getContext(), "conversationId", null);
            Long turnId = readLongFromContext(request.getContext(), "turnId", null);

            ConversationMessageDO row = new ConversationMessageDO();
            row.setConversationId(conversationId);
            row.setTurnId(turnId);
            row.setRole(ConversationMessageRole.TOOL_RESULT);
            row.setContent(buildToolResultContext(request, response));
            row.setToolName(request.getToolName());
            row.setVisibleInUi(0);
            row.setIncludeInContext(1);
            row.setDeleted(0);
            messageMapper.insert(row);
        } catch (RuntimeException ex) {
            log.warn("Failed to persist chat tool result message. toolName={}",
                    request == null ? "" : request.getToolName(), ex);
        }
    }

    // 构造工具调用的字符串描述
    private String buildToolResultContext(ToolCallRequest request, ToolCallResponse response) {
        StringBuilder builder = new StringBuilder();
        builder.append("Tool: ").append(request.getToolName()).append('\n');
        builder.append("Arguments: ").append(readArguments(request.getArguments())).append('\n');
        builder.append("Result: ").append(defaultText(response.getResult()));
        return builder.toString();
    }

    // 将整个json字符串转化为JsonNode
    private JsonNode readArguments(String arguments) {
        if (!hasText(arguments)) {
            return objectMapper.createObjectNode();
        }
        try {
            return objectMapper.readTree(arguments);
        } catch (Exception ex) {
            return objectMapper.valueToTree(arguments);
        }
    }

    // 将包含工具调用参数的json字符串转化为Map
    private Map<String, Object> readArgumentMap(String arguments) {
        if (!hasText(arguments)) {
            return new LinkedHashMap<>();
        }
        try {
            JsonNode root = objectMapper.readTree(arguments);
            if (!root.isObject()) {
                return new LinkedHashMap<>();
            }
            return objectMapper.convertValue(root, new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception ex) {
            return new LinkedHashMap<>();
        }
    }

    // 从工具调用上下文中，获取指定key对应的属性值
    private String readFromContext(Map<String, Object> context, String key, String defaultValue) {
        if (context == null) {
            return defaultValue == null ? "" : defaultValue;
        }
        Object value = context.get(key);
        if (value == null) {
            return defaultValue == null ? "" : defaultValue;
        }
        String text = String.valueOf(value);
        if (text.isBlank()) {
            return defaultValue == null ? "" : defaultValue;
        }
        return text;
    }

    private Long readLongFromContext(Map<String, Object> context, String key, Long defaultValue) {
        if (context == null || context.get(key) == null) {
            return defaultValue;
        }
        try {
            return Long.valueOf(String.valueOf(context.get(key)).trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    private Long parseLong(String value) {
        if (!hasText(value)) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String defaultText(String text) {
        return text == null ? "" : text;
    }

    private boolean hasText(String text) {
        return text != null && !text.isBlank();
    }
}
