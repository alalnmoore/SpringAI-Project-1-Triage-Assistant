package com.medical.assistant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("consultation_subject")
public class ConsultationSubjectDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String userId;
    private String subjectCode;
    private String displayName;
    private String ageText;
    private String gender;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;

}
