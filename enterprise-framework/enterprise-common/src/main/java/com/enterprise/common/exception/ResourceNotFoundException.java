package com.enterprise.common.exception;

import com.enterprise.common.dto.ResultCode;

public class ResourceNotFoundException extends BusinessException {
    public ResourceNotFoundException(String resourceName, Object id) {
        super(ResultCode.DATA_NOT_FOUND, resourceName + " not found with id: " + id);
    }

    public ResourceNotFoundException(String message) {
        super(ResultCode.DATA_NOT_FOUND, message);
    }
}
