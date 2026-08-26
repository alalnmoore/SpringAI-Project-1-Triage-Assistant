package com.medical.assistant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("conversation")
public class ConversationDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String userId;
    private String title;
    private Integer triageActive;
    private Long activeSubjectId;
    private Long activeCaseId;
    private Long activeTriageTurnId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
