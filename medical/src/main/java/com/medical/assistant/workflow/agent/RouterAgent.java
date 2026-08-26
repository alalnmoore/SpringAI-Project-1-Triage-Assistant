package com.medical.assistant.workflow.agent;

import com.medical.assistant.bo.chat.IntentRouteDecision;

public interface RouterAgent {

    IntentRouteDecision route(String message);

    default IntentRouteDecision route(String message,
                                      String activeFlow,
                                      String activeStage,
                                      String activeStageDescription) {
        return route(message);
    }
}
