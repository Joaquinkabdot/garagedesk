package com.garagedesk.common;

/** An upstream dependency (the LLM provider) failed. Mapped to HTTP 502 so clients can retry. */
public class ExternalServiceException extends RuntimeException {

    public ExternalServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
