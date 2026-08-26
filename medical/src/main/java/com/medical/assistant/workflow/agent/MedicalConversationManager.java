package com.medical.assistant.workflow.agent;

import com.medical.assistant.bo.agent.ConversationDispatchResult;
import com.medical.assistant.bo.agent.AgentStreamEvent;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface MedicalConversationManager {

    ConversationDispatchResult dispatch(String userId,
                                 Long conversationId,
                                 String message);

    default Flux<AgentStreamEvent> streamDispatch(String userId,
                                                  Long conversationId,
                                                  String message) {
        return Mono.fromSupplier(() -> AgentStreamEvent.result(dispatch(
                userId,
                conversationId,
                message))).flux();
    }
}
