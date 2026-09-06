package com.shzm.common.exception;

public class RateLimitExceededException extends ShzmException {
    public RateLimitExceededException(String message) {
        super(message);
    }
}
