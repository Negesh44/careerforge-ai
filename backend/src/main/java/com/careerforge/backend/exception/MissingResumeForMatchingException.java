package com.careerforge.backend.exception;

public class MissingResumeForMatchingException extends RuntimeException {
    public MissingResumeForMatchingException(String message) {
        super(message);
    }
}
