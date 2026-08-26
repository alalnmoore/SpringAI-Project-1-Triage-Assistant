package com.medical.assistant.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.chat-context")
public class ChatContextProperties {

    private int triggerUnsummarizedMessages = 20;
    private int keepRecentMessagesAfterCompact = 3;
}
