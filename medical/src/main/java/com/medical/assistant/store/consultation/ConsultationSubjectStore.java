package com.medical.assistant.store.consultation;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.medical.assistant.bo.consultation.ConsultationState;
import com.medical.assistant.entity.ConsultationSubjectDO;
import com.medical.assistant.mapper.ConsultationSubjectMapper;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ConsultationSubjectStore extends ServiceImpl<ConsultationSubjectMapper, ConsultationSubjectDO> {

    public ConsultationSubjectStore(ConsultationSubjectMapper subjectMapper) {
        this.baseMapper = subjectMapper;
    }

    public ConsultationSubjectDO create(String userId,
                                        String subjectCode,
                                        String displayName,
                                        String ageText,
                                        String gender) {
        ConsultationSubjectDO insert = new ConsultationSubjectDO();
        insert.setUserId(userId);
        insert.setSubjectCode(subjectCode);
        insert.setDisplayName(displayName);
        insert.setAgeText(ageText);
        insert.setGender(gender);
        save(insert);
        return insert;
    }

    public List<ConsultationSubjectDO> findActiveSubjects(String userId) {
        if (!hasText(userId)) {
            return List.of();
        }
        List<ConsultationSubjectDO> rows = list(new LambdaQueryWrapper<ConsultationSubjectDO>()
                .eq(ConsultationSubjectDO::getUserId, userId)
                .eq(ConsultationSubjectDO::getDeleted, 0)
                .orderByAsc(ConsultationSubjectDO::getId));
        return rows == null ? List.of() : rows;
    }

    public boolean existsActiveSubject(String userId, Long subjectId) {
        if (!hasText(userId) || subjectId == null) {
            return false;
        }
        long count = count(new LambdaQueryWrapper<ConsultationSubjectDO>()
                .eq(ConsultationSubjectDO::getUserId, userId)
                .eq(ConsultationSubjectDO::getId, subjectId)
                .eq(ConsultationSubjectDO::getDeleted, 0));
        return count > 0;
    }

    // 更新subject
    public void updateSubjectAgeAndGender(ConsultationState.Subject subject) {
        update(new LambdaUpdateWrapper<ConsultationSubjectDO>()
                .eq(ConsultationSubjectDO::getId, subject.getSubjectId())
                .set(ConsultationSubjectDO::getAgeText, subject.getAgeText())
                .set(ConsultationSubjectDO::getGender, subject.getGender())
        );
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
