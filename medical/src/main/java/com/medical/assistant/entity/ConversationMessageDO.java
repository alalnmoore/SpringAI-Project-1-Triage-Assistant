package com.medical.assistant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("conversation_message")
public class ConversationMessageDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long conversationId;
    private Long turnId;
    private String role;
    private String content;
    private String toolName;
    private Integer visibleInUi;
    private Integer includeInContext;
    @TableLogic
    private Integer deleted;

    public void setConversationId(String conversationId) {
        this.conversationId = parseId(conversationId);
    }

    public void setConversationId(Long conversationId) {
        this.conversationId = conversationId;
    }

    private Long parseId(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
