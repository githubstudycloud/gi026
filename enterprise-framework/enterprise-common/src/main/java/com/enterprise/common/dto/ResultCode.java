package com.enterprise.common.dto;

import lombok.Getter;

/**
 * Business result codes following HTTP semantics.
 */
@Getter
public enum ResultCode {

    // 2xx Success
    SUCCESS(200, "Success"),
    CREATED(201, "Created"),

    // 4xx Client errors
    BAD_REQUEST(400, "Bad Request"),
    UNAUTHORIZED(401, "Unauthorized"),
    FORBIDDEN(403, "Forbidden"),
    NOT_FOUND(404, "Not Found"),
    METHOD_NOT_ALLOWED(405, "Method Not Allowed"),
    CONFLICT(409, "Conflict"),
    UNPROCESSABLE_ENTITY(422, "Validation Failed"),
    TOO_MANY_REQUESTS(429, "Too Many Requests"),

    // 5xx Server errors
    INTERNAL_ERROR(500, "Internal Server Error"),
    SERVICE_UNAVAILABLE(503, "Service Unavailable"),

    // Business codes (1xxx)
    BIZ_ERROR(1000, "Business Error"),
    DATA_NOT_FOUND(1001, "Data Not Found"),
    DATA_DUPLICATE(1002, "Data Already Exists"),
    PARAM_ERROR(1003, "Parameter Error"),
    TOKEN_EXPIRED(1004, "Token Expired"),
    TOKEN_INVALID(1005, "Token Invalid"),
    ACCOUNT_DISABLED(1006, "Account Disabled"),
    PERMISSION_DENIED(1007, "Permission Denied"),
    RATE_LIMIT_EXCEEDED(1008, "Rate Limit Exceeded"),
    IDEMPOTENT_REPEATED(1009, "Repeated Request");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
