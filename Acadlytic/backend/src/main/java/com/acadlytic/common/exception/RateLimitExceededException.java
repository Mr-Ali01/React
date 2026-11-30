package com.acadlytic.common.exception;

import org.springframework.http.HttpStatus;

public class RateLimitExceededException extends AppException {

    private final long retryAfterSeconds;

    public RateLimitExceededException(String message, long retryAfterSeconds) {
        this("RATE_LIMIT_EXCEEDED", message, retryAfterSeconds);
    }

    public RateLimitExceededException(String errorCode, String message, long retryAfterSeconds) {
        super(errorCode, message, HttpStatus.TOO_MANY_REQUESTS);
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
