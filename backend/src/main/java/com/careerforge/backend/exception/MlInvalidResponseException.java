package com.careerforge.backend.exception;

public class MlInvalidResponseException extends RuntimeException {
    public MlInvalidResponseException(String message) {
        super(message);
    }
}
