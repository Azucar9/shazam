package com.shzm.common.exception;

public class ShzmException extends RuntimeException {
    public ShzmException(String message) {
        super(message);
    }

    public ShzmException(String message, Throwable cause) {
        super(message, cause);
    }
}
