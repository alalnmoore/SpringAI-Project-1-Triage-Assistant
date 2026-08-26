package com.medical.assistant.bo.agent;

import com.alibaba.cloud.ai.graph.NodeOutput;

public record AgentStreamEvent(Type type,
                               NodeOutput nodeOutput,
                               ConversationDispatchResult result,
                               String deltaText) {

    public static AgentStreamEvent node(NodeOutput nodeOutput) {
        return new AgentStreamEvent(Type.NODE, nodeOutput, null, null);
    }

    public static AgentStreamEvent result(ConversationDispatchResult result) {
        return new AgentStreamEvent(Type.RESULT, null, result, null);
    }

    public static AgentStreamEvent messageDelta(String deltaText) {
        return new AgentStreamEvent(Type.MESSAGE_DELTA, null, null, deltaText);
    }

    public enum Type {
        NODE,
        MESSAGE_DELTA,
        RESULT
    }
}
