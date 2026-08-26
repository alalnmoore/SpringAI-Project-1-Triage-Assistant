package com.medical.assistant.store.consultation;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.medical.assistant.bo.consultation.ConsultationState;
import com.medical.assistant.entity.ConsultationSubjectDO;
import com.medical.assistant.entity.ConversationDO;
import com.medical.assistant.mapper.ConversationMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class ConsultationStateStore extends ServiceImpl<ConversationMapper, ConversationDO> {

    private final ConsultationSubjectStore subjectStore;

    public ConsultationStateStore(ConversationMapper conversationMapper,
                                  ConsultationSubjectStore subjectStore) {
        this.baseMapper = conversationMapper;
        this.subjectStore = subjectStore;
    }

    // 针对新的一次分诊，创建一个新的ConsultationState对象
    public ConsultationState newConsultationState(String userId, Long conversationId) {
        ConsultationState state = new ConsultationState();
        state.setUserId(userId);
        state.setConversationId(conversationId);
        // 查询consultation_subject表，给state对象添加已知的病患列表
        addKnownSubjects(state, userId);
        return state;
    }

    public boolean isTriageActive(Long conversationId) {
        if (conversationId == null) {
            return false;
        }
        ConversationDO conversation = getById(conversationId);
        return conversation != null
                && !Integer.valueOf(1).equals(conversation.getDeleted())
                && Integer.valueOf(1).equals(conversation.getTriageActive());
    }

    public void saveActiveSubjectState(ConsultationState state) {
        LambdaUpdateWrapper<ConversationDO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(ConversationDO::getActiveSubjectId, state.getActiveSubjectId())
                .eq(ConversationDO::getId, state.getConversationId());
        update(wrapper);
    }

    public void updateActiveCase(ConsultationState state) {
        LambdaUpdateWrapper<ConversationDO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(ConversationDO::getActiveCaseId, state.getActiveCaseId())
                .eq(ConversationDO::getId, state.getConversationId());
        update(wrapper);
    }

    public void clearConversationTriageState(Long conversationId) {
        if (conversationId == null) {
            return;
        }
        LambdaUpdateWrapper<ConversationDO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(ConversationDO::getTriageActive, 0)
                .set(ConversationDO::getActiveSubjectId, null)
                .set(ConversationDO::getActiveCaseId, null)
                .set(ConversationDO::getActiveTriageTurnId, null)
                .eq(ConversationDO::getId, conversationId)
                .eq(ConversationDO::getDeleted, 0);
        update(wrapper);
    }

    // 更新state，以及数据库中的分诊状态
    public void saveTriageStarted(ConsultationState state) {
        // 设置当前状态为分诊活跃状态
        state.setTriageActive(true);
        state.setActiveSubjectId((Long) null);
        state.setActiveCaseId((Long) null);
        // 更新会话的分诊状态
        LambdaUpdateWrapper<ConversationDO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(ConversationDO::getTriageActive, 1)
                .set(ConversationDO::getActiveSubjectId, null)
                .set(ConversationDO::getActiveCaseId, null)
                .eq(ConversationDO::getId, state.getConversationId());
        update(wrapper);
    }

    public void saveActiveTriageTurnId(Long conversationId, Long turnId) {
        LambdaUpdateWrapper<ConversationDO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(ConversationDO::getActiveTriageTurnId, turnId)
                .eq(ConversationDO::getId, conversationId);
        update(wrapper);
    }

    public void clearActiveTriageTurnId(Long conversationId) {
        saveActiveTriageTurnId(conversationId, null);
    }

    public Long findActiveTriageTurnId(Long conversationId) {
        if (conversationId == null) {
            return null;
        }
        ConversationDO conversation = getById(conversationId);
        if (conversation == null || Integer.valueOf(1).equals(conversation.getDeleted())) {
            return null;
        }
        return conversation.getActiveTriageTurnId();
    }

    public void finishTriage(ConsultationState state) {
        if (state == null || !hasText(state.getConversationId())) {
            return;
        }
        LambdaUpdateWrapper<ConversationDO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(ConversationDO::getTriageActive, 0)
                .set(ConversationDO::getActiveSubjectId, null)
                .set(ConversationDO::getActiveCaseId, null)
                .eq(ConversationDO::getId, state.getConversationId());
        update(wrapper);
    }

    // 从数据库中查询出当前用户所提及过的病患，并添加到state对象中
    private void addKnownSubjects(ConsultationState state, String userId) {
        if (!hasText(userId)) {
            state.setKnownSubjects(List.of());
            return;
        }
        List<ConsultationSubjectDO> rows = subjectStore.list(new LambdaQueryWrapper<ConsultationSubjectDO>()
                .eq(ConsultationSubjectDO::getUserId, userId)
                .orderByAsc(ConsultationSubjectDO::getId));
        if (rows == null || rows.isEmpty()) {
            state.setKnownSubjects(List.of());
            return;
        }
        List<ConsultationState.Subject> subjects = new ArrayList<>();
        for (ConsultationSubjectDO row : rows) {
            ConsultationState.Subject subject = toSubject(row);
            subjects.add(subject);
        }
        state.setKnownSubjects(subjects);
    }

    private ConsultationState.Subject toSubject(ConsultationSubjectDO row) {
        ConsultationState.Subject subject = new ConsultationState.Subject();
        subject.setSubjectId(row.getId());
        subject.setSubjectCode(row.getSubjectCode());
        subject.setDisplayName(row.getDisplayName());
        subject.setAgeText(row.getAgeText());
        subject.setGender(row.getGender());
        return subject;
    }

    private boolean hasText(Long value) {
        return value != null;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
