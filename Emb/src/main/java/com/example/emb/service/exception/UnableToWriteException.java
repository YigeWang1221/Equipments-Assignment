package com.example.emb.service.exception;

public class UnableToWriteException extends RuntimeException{
    public UnableToWriteException() {
        super();
    }

    public UnableToWriteException(String message) {
        super(message);
    }

    public UnableToWriteException(String message, Throwable cause) {
        super(message, cause);
    }

    public UnableToWriteException(Throwable cause) {
        super(cause);
    }

    protected UnableToWriteException(String message, Throwable cause, boolean enableSuppression, boolean writableStackTrace) {
        super(message, cause, enableSuppression, writableStackTrace);
    }
}
