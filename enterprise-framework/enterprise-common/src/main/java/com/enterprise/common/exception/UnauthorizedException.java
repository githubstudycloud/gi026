package com.enterprise.common.exception;

import com.enterprise.common.dto.ResultCode;

public class UnauthorizedException extends BusinessException {
    public UnauthorizedException() {
        super(ResultCode.UNAUTHORIZED);
    }

    public UnauthorizedException(String message) {
        super(ResultCode.UNAUTHORIZED, message);
    }
}
