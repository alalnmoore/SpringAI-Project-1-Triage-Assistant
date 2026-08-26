package com.medical.assistant.exception;

import com.medical.assistant.constant.ErrorCode;

public class NotFoundException extends AppException {

    public NotFoundException(String message) {
        super(ErrorCode.NOT_FOUND, message);
    }
}
