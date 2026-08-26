package com.medical.assistant.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "external.symptom-align")
public class SymptomAlignProperties {

    private int vectorTopK = 6;
    private double vectorThreshold = 0.50d;
    private int rerankTopK = 3;

    public int getVectorTopK() {
        return vectorTopK;
    }

    public void setVectorTopK(int vectorTopK) {
        this.vectorTopK = vectorTopK;
    }

    public double getVectorThreshold() {
        return vectorThreshold;
    }

    public void setVectorThreshold(double vectorThreshold) {
        this.vectorThreshold = vectorThreshold;
    }

    public int getRerankTopK() {
        return rerankTopK;
    }

    public void setRerankTopK(int rerankTopK) {
        this.rerankTopK = rerankTopK;
    }

}
