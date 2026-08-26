package com.medical.assistant.exception;

public class EmptyStructuredResponseException extends IllegalStateException {

    public EmptyStructuredResponseException(String nodeName) {
        super(nodeName + " returned an empty structured LLM response.");
    }
}
