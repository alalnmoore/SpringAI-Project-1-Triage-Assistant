package com.medical.assistant.exception;

import com.medical.assistant.constant.ErrorCode;

public class AuthException extends AppException {

    public AuthException(String message) {
        super(ErrorCode.UNAUTHORIZED, message);
    }
}
