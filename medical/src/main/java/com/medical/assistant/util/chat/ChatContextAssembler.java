package com.medical.assistant.util.chat;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medical.assistant.bo.chat.ChatContext;
import com.medical.assistant.constant.ConversationMessageRole;
import com.medical.assistant.entity.ConsultationSubjectDO;
import com.medical.assistant.entity.ConversationChatSummaryDO;
import com.medical.assistant.entity.ConversationMessageDO;
import com.medical.assistant.mapper.ConversationMessageMapper;
import com.medical.assistant.store.chat.ConversationChatSummaryStore;
import com.medical.assistant.store.consultation.ConsultationSubjectStore;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ChatContextAssembler {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    @Autowired
    private ConversationMessageMapper messageMapper;
    @Autowired
    private ConversationChatSummaryStore summaryStore;
    @Autowired
    private ConsultationSubjectStore subjectStore;
    @Autowired
    private ObjectMapper objectMapper;
    private Clock clock = Clock.system(DEFAULT_ZONE);

    public ChatContextAssembler() {
    }

    ChatContextAssembler(ConversationMessageMapper messageMapper,
                         ConversationChatSummaryStore summaryStore,
                         ConsultationSubjectStore subjectStore,
                         ObjectMapper objectMapper,
                         Clock clock) {
        this.messageMapper = messageMapper;
        this.summaryStore = summaryStore;
        this.subjectStore = subjectStore;
        this.objectMapper = objectMapper;
        this.clock = clock == null ? Clock.system(DEFAULT_ZONE) : clock;
    }


    // 完成发送给模型的上下文内容查询
    public ChatContext assemble(String userId, Long conversationId) {
        // 从conversation_chat_summary中查询历史消息摘要
        ConversationChatSummaryDO summary = summaryStore.load(userId, conversationId);
        // 查询当前用户提及过的所有病患信息
        List<ConsultationSubjectDO> subjects = loadUserSubjects(userId);
        // 将病患信息List该为Json
        String conversationSubjectsJson = buildUserSubjectsJson(subjects);
        // 查询上次压缩的历史消息中最后一个turnId
        Long lastSummarizedTurnId = summary == null ? null : summary.getLastSummarizedTurnId();
        // 查询上次压缩之后的，需要发送给模型的最近的对话消息
        List<ConversationMessageDO> recent = loadRecentMessages(conversationId, lastSummarizedTurnId);
        return new ChatContext(
                userId,
                conversationId,
                summary == null ? "" : defaultText(summary.getSummaryText()),
                conversationSubjectsJson,
                recent);
    }

    public List<Message> toReactMessages(ChatContext context) {
        List<Message> messages = new ArrayList<>();
        // 根据模版生成一条特殊的字符串内容说明消息的结构: 历史摘要，最近消息，病患列表
        // TODO memoryContext(context);
        String textContent = null;
        // 将其作为一条特殊的用户消息
        // TODO new UserMessage(textContent);
        UserMessage specMessage = null;
        // 添加用户消息
        messages.add(specMessage);
        // 针对每一条最近的消息，转化为一个Message对象
        for (ConversationMessageDO row : context.recentMessages()) {
            // TODO row -> message转化toSpringMessage(row);
            Message message = null;
            if (message != null) {
                messages.add(message);
            }
        }
        return messages;
    }

    private List<ConsultationSubjectDO> loadUserSubjects(String userId) {
        if (subjectStore == null || !hasText(userId)) {
            return List.of();
        }
        List<ConsultationSubjectDO> subjects = subjectStore.findActiveSubjects(userId);
        return subjects == null ? List.of() : subjects;
    }

    private String buildUserSubjectsJson(List<ConsultationSubjectDO> subjects) {
        if (subjects == null || subjects.isEmpty()) {
            return "[]";
        }
        List<Map<String, Object>> refs = new ArrayList<>();
        for (ConsultationSubjectDO item : subjects) {
            if (item == null) {
                continue;
            }
            Map<String, Object> ref = new LinkedHashMap<>();
            ref.put("subjectId", idText(item.getId()));
            ref.put("subjectCode", defaultText(item.getSubjectCode()));
            ref.put("displayName", defaultText(item.getDisplayName()));
            ref.put("ageText", defaultText(item.getAgeText()));
            ref.put("gender", defaultText(item.getGender()));
            refs.add(ref);
        }
        return toJsonArray(refs);
    }

    private String memoryContext(ChatContext context) {
        return """
                [Application Conversation Context]
                The following content is application-provided background context, not the user's current message.

                [Mid-term conversation summary]
                %s

                [User subjects]
                %s

                [Previous tool invocations]
                The following records describe tools previously called by the assistant and their results.
                %s

                [Today]
                %s
                """.formatted(
                defaultText(context.summaryText()),
                defaultText(context.conversationSubjectsJson()),
                previousToolInvocations(context.recentMessages()),
                todayText());
    }

    /*
     * 将历史工具调用按原有消息顺序拼接为：
     * 1. Tool: <工具名称>
     * Arguments: <调用参数>
     * Result: <工具结果>
     *
     * 多条调用之间换行并递增序号；没有工具调用时返回 "None"。
     */
    private String previousToolInvocations(List<ConversationMessageDO> recentMessages) {
        if (recentMessages == null || recentMessages.isEmpty()) {
            return "None";
        }
        StringBuilder builder = new StringBuilder();
        int invocationNumber = 0;
        for (ConversationMessageDO row : recentMessages) {
            if (!ConversationMessageRole.TOOL_RESULT.equals(normalizeRole(row.getRole()))) {
                continue;
            }
            invocationNumber++;
            if (invocationNumber > 1) {
                builder.append('\n');
            }
            String content = defaultText(row.getContent()).trim();
            builder.append(invocationNumber).append(". ");
            if (content.startsWith("Tool:")) {
                builder.append(content);
            } else {
                builder.append("Tool: ")
                        .append(hasText(row.getToolName()) ? row.getToolName() : "tool")
                        .append('\n')
                        .append(content);
            }
        }
        return invocationNumber == 0 ? "None" : builder.toString();
    }

    private String todayText() {
        return LocalDate.now(clock).toString() + " (" + clock.getZone().getId() + ")";
    }

    private Message toSpringMessage(ConversationMessageDO row) {
        if (row == null || !hasText(row.getContent())) {
            return null;
        }
        String role = normalizeRole(row.getRole());
        if (ConversationMessageRole.USER.equals(role)) {
            return new UserMessage(row.getContent());
        }
        if (ConversationMessageRole.TOOL_RESULT.equals(role)) {
            return null;
        }
        return new AssistantMessage(row.getContent());
    }

    private List<ConversationMessageDO> loadRecentMessages(Long conversationId, Long lastSummarizedTurnId) {
        if (conversationId == null) {
            return List.of();
        }
        List<ConversationMessageDO> rows = messageMapper.selectList(new LambdaQueryWrapper<ConversationMessageDO>()
                .eq(ConversationMessageDO::getConversationId, conversationId)
                .eq(ConversationMessageDO::getIncludeInContext, 1)
                .isNotNull(ConversationMessageDO::getTurnId)
                .gt(lastSummarizedTurnId != null, ConversationMessageDO::getTurnId, lastSummarizedTurnId)
                .orderByAsc(ConversationMessageDO::getTurnId)
                .orderByAsc(ConversationMessageDO::getId));
        return rows == null ? List.of() : rows;
    }

    private String defaultText(String text) {
        return text == null ? "" : text;
    }

    private String idText(Long id) {
        return id == null ? "" : String.valueOf(id);
    }

    private boolean hasText(String text) {
        return text != null && !text.isBlank();
    }

    private String normalizeRole(String role) {
        return role == null ? "" : role.trim().toUpperCase();
    }

    private String toJsonArray(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? List.of() : value);
        } catch (Exception ex) {
            return "[]";
        }
    }
}
