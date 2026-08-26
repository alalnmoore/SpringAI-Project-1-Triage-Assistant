package com.medical.assistant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.medical.assistant.entity.ConversationMessageDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ConversationMessageMapper extends BaseMapper<ConversationMessageDO> {
}
