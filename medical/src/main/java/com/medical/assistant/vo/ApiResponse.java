package com.medical.assistant.vo;

import com.medical.assistant.constant.ErrorCode;
public record ApiResponse<T>(int code, String message, T data) {

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getDefaultMessage(), data);
    }

    public static <T> ApiResponse<T> failure(ErrorCode errorCode, String message) {
        String finalMessage = message == null || message.isBlank() ? errorCode.getDefaultMessage() : message;
        return new ApiResponse<>(errorCode.getCode(), finalMessage, null);
    }
}
