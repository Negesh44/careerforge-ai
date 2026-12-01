package com.careerforge.backend.exception;

public class UnreadableResumeException extends RuntimeException {
    public UnreadableResumeException(String message) {
        super(message);
    }
}
