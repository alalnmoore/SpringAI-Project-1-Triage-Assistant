package com.medical.assistant.store.chat;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.medical.assistant.entity.ConversationChatSummaryDO;
import com.medical.assistant.mapper.ConversationChatSummaryMapper;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class ConversationChatSummaryStore extends ServiceImpl<ConversationChatSummaryMapper, ConversationChatSummaryDO> {

    public ConversationChatSummaryStore(ConversationChatSummaryMapper mapper) {
        this.baseMapper = mapper;
    }

    public ConversationChatSummaryDO load(String userId, Long conversationId) {
        if (!hasText(userId) || conversationId == null) {
            return null;
        }
        return getOne(new LambdaQueryWrapper<ConversationChatSummaryDO>()
                .eq(ConversationChatSummaryDO::getUserId, userId)
                .eq(ConversationChatSummaryDO::getConversationId, conversationId)
                .eq(ConversationChatSummaryDO::getDeleted, 0)
                .last("limit 1"), false);
    }

    public void upsert(String userId,
                       Long conversationId,
                       String summaryText,
                       Long lastSummarizedTurnId) {
        if (!hasText(userId) || conversationId == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        ConversationChatSummaryDO existing = load(userId, conversationId);
        if (existing == null) {
            ConversationChatSummaryDO insert = new ConversationChatSummaryDO();
            insert.setUserId(userId);
            insert.setConversationId(conversationId);
            insert.setSummaryText(defaultText(summaryText));
            insert.setLastSummarizedTurnId(lastSummarizedTurnId);
            insert.setCreatedAt(now);
            insert.setUpdatedAt(now);
            insert.setDeleted(0);
            save(insert);
            return;
        }
        update(new LambdaUpdateWrapper<ConversationChatSummaryDO>()
                .set(ConversationChatSummaryDO::getSummaryText, defaultText(summaryText))
                .set(ConversationChatSummaryDO::getLastSummarizedTurnId, lastSummarizedTurnId)
                .set(ConversationChatSummaryDO::getUpdatedAt, now)
                .eq(ConversationChatSummaryDO::getUserId, userId)
                .eq(ConversationChatSummaryDO::getConversationId, conversationId)
                .eq(ConversationChatSummaryDO::getDeleted, 0));
    }

    public void delete(String userId, Long conversationId) {
        if (!hasText(userId) || conversationId == null) {
            return;
        }
        update(new LambdaUpdateWrapper<ConversationChatSummaryDO>()
                .set(ConversationChatSummaryDO::getDeleted, 1)
                .set(ConversationChatSummaryDO::getUpdatedAt, LocalDateTime.now())
                .eq(ConversationChatSummaryDO::getUserId, userId)
                .eq(ConversationChatSummaryDO::getConversationId, conversationId)
                .eq(ConversationChatSummaryDO::getDeleted, 0));
    }

    private String defaultText(String text) {
        return text == null ? "" : text;
    }

    private boolean hasText(String text) {
        return text != null && !text.isBlank();
    }
}
