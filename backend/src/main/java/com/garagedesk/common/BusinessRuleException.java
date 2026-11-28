package com.garagedesk.common;

/**
 * A request that is well-formed but violates a workshop rule (double booking, insufficient stock,
 * invalid status transition...). Mapped to HTTP 409 with a machine-readable {@code code}.
 */
public class BusinessRuleException extends RuntimeException {

    private final String code;

    public BusinessRuleException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
