package com.medical.assistant.exception;

import com.medical.assistant.constant.ErrorCode;

public class BusinessException extends AppException {

    public BusinessException(String message) {
        super(ErrorCode.BAD_REQUEST, message);
    }
}
