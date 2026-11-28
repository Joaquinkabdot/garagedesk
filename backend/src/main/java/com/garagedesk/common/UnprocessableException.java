package com.garagedesk.common;

/** The input was understood but cannot be processed (e.g. an unreadable delivery note). HTTP 422. */
public class UnprocessableException extends RuntimeException {

    public UnprocessableException(String message) {
        super(message);
    }

    public UnprocessableException(String message, Throwable cause) {
        super(message, cause);
    }
}
