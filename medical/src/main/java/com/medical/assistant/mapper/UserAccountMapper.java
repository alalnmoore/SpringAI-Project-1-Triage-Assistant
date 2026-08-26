package com.medical.assistant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.medical.assistant.entity.UserAccountDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserAccountMapper extends BaseMapper<UserAccountDO> {
}
