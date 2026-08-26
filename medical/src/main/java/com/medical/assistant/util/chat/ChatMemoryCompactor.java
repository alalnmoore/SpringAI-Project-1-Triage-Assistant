package com.medical.assistant.util.chat;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.medical.assistant.entity.ConversationChatSummaryDO;
import com.medical.assistant.entity.ConversationMessageDO;
import com.medical.assistant.mapper.ConversationMessageMapper;
import com.medical.assistant.properties.ChatContextProperties;
import com.medical.assistant.store.chat.ConversationChatSummaryStore;
import io.micrometer.common.util.StringUtils;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ChatMemoryCompactor {

    private final ConversationMessageMapper messageMapper;
    private final ConversationChatSummaryStore summaryStore;
    private final ChatContextProperties properties;
    private final ChatModel chatModel;

    public ChatMemoryCompactor(ConversationMessageMapper messageMapper,
                               ConversationChatSummaryStore summaryStore,
                               ChatContextProperties properties,
                               ChatModel chatModel) {
        this.messageMapper = messageMapper;
        this.summaryStore = summaryStore;
        this.properties = properties;
        this.chatModel = chatModel;
    }

    public void compact(String userId, Long conversationId) {
        // 查询指定用户会话的摘要记忆
        // TODO summaryStore.load(userId, conversationId);
        ConversationChatSummaryDO summary = null;
        // 获取上次压缩的最后一轮会话的turnId
        Long lastSummarizedTurnId = summary == null ? null : summary.getLastSummarizedTurnId();
        // 获取摘要文本
        String existingSummary = summary == null ? "" : defaultText(summary.getSummaryText());

        // 获取自上次压缩之后的turnId集合
        // TODO selectChatTurnIdsAfter(conversationId, lastSummarizedTurnId);
        List<Long> turnIds = null;
        // 获取触发压缩的轮次阈值
        int triggerTurns = properties.getTriggerUnsummarizedMessages();
        // 获取触发压缩后，可以保留的最近对话的轮次数量
        int keepTurns = properties.getKeepRecentMessagesAfterCompact();
        if (turnIds == null || turnIds.size() < triggerTurns) {
            return;
        }
        // 需要压缩的轮次数量
        // TODO turnIds.size() - keepTurns;
        int archiveEnd = -1;
        // 截取需要压缩的turnId集合
        // TODO turnIds.subList(0, archiveEnd);
        List<Long> archivedTurnIds = null;
        // 获取需要保留到最近消息中的turnId集合
        // TODO turnIds.subList(archiveEnd, turnIds.size());
        List<Long> keptTurnIds = null;
        // 根据turnId集合查询需要压缩的消息集合
        // TODO selectChatMessagesByTurnIds(conversationId, archivedTurnIds);
        List<ConversationMessageDO> archivedMessages = null;
        if (archivedMessages == null || archivedMessages.isEmpty()) {
            return;
        }
        // 根据turnId查询需要保留的消息集合
        // TODO selectChatMessagesByTurnIds(conversationId, keptTurnIds);
        List<ConversationMessageDO> overlapMessages = null;
        // 计算本次压缩的最后一轮的turnId
        Long summarizedTurnId = archivedTurnIds.get(archivedTurnIds.size() - 1);
        // 利用模型进行压缩
        // TODO summarize(existingSummary, archivedMessages, overlapMessages);
        String newSummary = null;
        if (!StringUtils.isEmpty(newSummary)) {
            // 保存用户会话的最新摘要信息
            summaryStore.upsert(userId, conversationId, newSummary, summarizedTurnId);
        }

    }

    private List<Long> selectChatTurnIdsAfter(Long conversationId, Long lastTurnId) {
        if (conversationId == null) {
            return List.of();
        }
        return messageMapper.selectList(new LambdaQueryWrapper<ConversationMessageDO>()
                        // 只查询turnId
                        .select(ConversationMessageDO::getTurnId)
                        .eq(ConversationMessageDO::getConversationId, conversationId)
                         // 必须是模型可见的
                        .eq(ConversationMessageDO::getIncludeInContext, 1)
                         // 大于上一次压缩的最后一个turnId
                        .gt(lastTurnId != null, ConversationMessageDO::getTurnId, lastTurnId)
                        .groupBy(ConversationMessageDO::getTurnId)
                        .orderByAsc(ConversationMessageDO::getTurnId))
                .stream()
                .map(messageDO -> messageDO.getTurnId())
                .toList();
    }

    private List<ConversationMessageDO> selectChatMessagesByTurnIds(Long conversationId, List<Long> turnIds) {
        if (conversationId == null || turnIds == null || turnIds.isEmpty()) {
            return List.of();
        }
        return messageMapper.selectList(new LambdaQueryWrapper<ConversationMessageDO>()
                .eq(ConversationMessageDO::getConversationId, conversationId)
                .eq(ConversationMessageDO::getIncludeInContext, 1)
                .in(ConversationMessageDO::getTurnId, turnIds)
                .orderByAsc(ConversationMessageDO::getTurnId)
                .orderByAsc(ConversationMessageDO::getId));
    }

    private String summarize(String existingSummary,
                             List<ConversationMessageDO> archivedMessages,
                             List<ConversationMessageDO> overlapMessages) {
        // 构造发送给模型的提示词，提示词中包含之前的历史消息摘要，待压缩的新的历史消息集合，保留下来的消息集合
        String source = buildCompactSource(existingSummary, archivedMessages, overlapMessages);
        try {
            // 调用模型压缩
            // TODO compactPrompt(source);
            String message = null;
            String text = chatModel.call(message);
            if (text != null && !text.isBlank()) {
                return text.trim();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    private String buildCompactSource(String existingSummary,
                                      List<ConversationMessageDO> archivedMessages,
                                      List<ConversationMessageDO> overlapMessages) {
        StringBuilder builder = new StringBuilder();
        if (existingSummary != null && !existingSummary.isBlank()) {
            builder.append("[Prior summary]\n").append(existingSummary.trim()).append("\n\n");
        }
        builder.append("[Archived CHAT turns to summarize]\n");
        for (ConversationMessageDO message : archivedMessages) {
            appendMessage(builder, message);
        }
        if (overlapMessages != null && !overlapMessages.isEmpty()) {
            builder.append("\n[Recent turns for continuity only - do not summarize as new facts]\n");
            for (ConversationMessageDO message : overlapMessages) {
                appendMessage(builder, message);
            }
        }
        return builder.toString();
    }

    private String compactPrompt(String source) {
        return """
                你是医疗助手聊天记忆压缩器，不是问诊医生，也不是最终回复助手。
                任务：
                将已有滚动摘要和本次要归档的 CHAT turns 合并为新的中期记忆摘要。
                该摘要会作为后续普通聊天的背景上下文，替代旧 turns 出现在模型上下文中。
                聊天场景不包含完整分诊过程；如果出现分诊相关内容，通常只应保留分诊结论摘要、历史病例查询结论或用户围绕这些结论的追问。
                你只负责提炼对后续聊天仍有价值的上下文，不负责继续问诊、补充医学判断或生成面向用户的回复。

                必须保留：
                - 用户当前聊天目标、正在讨论的主题、明确提出且后续需要承接的问题。
                - 用户提到的人物关系、患者对象和称呼，例如本人、我妈、孩子；如果能确定，要保留它们和历史病例或分诊结论的关联。
                - 用户用于查询历史病例或分诊结果的条件，例如日期、患者对象、症状关键词、疾病或科室，以及查询得到的关键结论；要标明属于历史信息或工具结果。
                - 用户自述的医疗相关事实，包括症状、部位、持续时间、诱因、缓解因素、既往史、用药史、过敏史等；必须保留时间范围、来源、对象和不确定性。
                - 用户已经确认、否认或更正过的重要信息，尤其是患者对象、症状含义、时间范围、查询条件和助手先前理解错误的地方。
                - 用户偏好的回答方式、明确约束、禁忌和要求后续记住的内容。
                - 普通聊天中已经形成且后续可能继续引用的关键结论或解释，但要标明它来自聊天上下文、历史信息或工具结果。

                必须避免：
                - 不要重复已有摘要。
                - 不要保留寒暄、继续、谢谢等低信息内容。
                - 不要总结完整分诊采集过程；已完成分诊只保留最终结论摘要或后续聊天需要引用的最小信息。
                - 不要把历史问诊 case、历史病例或工具返回内容当作当前新症状。
                - 不要把助手推测、未被用户确认的解释写成确定事实。
                - 不要编造诊断、病因、用药建议。
                - 不要保留完整工具 payload。
                - 不要总结 Recent turns；它们只用于理解上下文衔接。

                输出要求：
                - 使用第三人称中文。
                - 简洁但完整，优先使用短句或条目。
                - 输出合并后的中期记忆摘要文本；如果确实没有任何可保留信息，输出空字符串""，不要输出占位句。

                输入：
                %s
                """.formatted(source);
    }

    private void appendMessage(StringBuilder builder, ConversationMessageDO message) {
        if (message == null) {
            return;
        }
        builder.append("turnId=").append(message.getTurnId() == null ? "" : message.getTurnId())
                .append(" ")
                .append(normalizeRole(message.getRole()));
        if (message.getToolName() != null && !message.getToolName().isBlank()) {
            builder.append("(").append(message.getToolName()).append(")");
        }
        builder.append(": ")
                .append(defaultText(message.getContent()))
                .append('\n');
    }

    private String normalizeRole(String role) {
        return role == null ? "MESSAGE" : role.trim().toUpperCase();
    }

    private String defaultText(String text) {
        return text == null ? "" : text;
    }
}
