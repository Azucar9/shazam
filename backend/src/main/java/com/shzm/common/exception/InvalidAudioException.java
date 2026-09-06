package com.shzm.common.exception;

public class InvalidAudioException extends ShzmException {
    public InvalidAudioException(String message) {
        super(message);
    }

    public InvalidAudioException(String message, Throwable cause) {
        super(message, cause);
    }
}
