package com.medical.assistant.store.graph;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.medical.assistant.entity.GraphThreadDO;
import com.medical.assistant.mapper.GraphThreadMapper;
import org.springframework.stereotype.Component;


/*
     访问graph快照
 */
@Component
public class GraphCheckpointStore {

    private final GraphThreadMapper graphThreadMapper;

    public GraphCheckpointStore(GraphThreadMapper graphThreadMapper) {
        this.graphThreadMapper = graphThreadMapper;
    }

    public int deleteWorkflowCheckpoint(String threadName) {
        if (threadName == null || threadName.isBlank()) {
            return 0;
        }
        QueryWrapper<GraphThreadDO> wrapper = new QueryWrapper<>();
        wrapper.eq("thread_name", threadName);
        return graphThreadMapper.delete(wrapper);
    }
}
