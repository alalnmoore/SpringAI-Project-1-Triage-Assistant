package com.medical.assistant.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "external.es")
public class ExternalEsProperties {

    private String url;
    private String username;
    private String password;
    private int embeddingDims = 1536;

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public int getEmbeddingDims() {
        return embeddingDims;
    }

    public void setEmbeddingDims(int embeddingDims) {
        this.embeddingDims = embeddingDims;
    }
}
