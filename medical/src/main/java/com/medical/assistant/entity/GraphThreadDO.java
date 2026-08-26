package com.medical.assistant.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("GRAPH_THREAD")
public class GraphThreadDO {

    @TableId("thread_id")
    private String threadId;
    @TableField("thread_name")
    private String threadName;
    @TableField("is_released")
    private Integer isReleased;
}
