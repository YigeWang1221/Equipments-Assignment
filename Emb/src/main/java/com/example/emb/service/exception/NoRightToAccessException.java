package com.example.emb.service.exception;

public class NoRightToAccessException extends ServiceException{
    public NoRightToAccessException() {
        super();
    }

    public NoRightToAccessException(String message) {
        super(message);
    }

    public NoRightToAccessException(String message, Throwable cause) {
        super(message, cause);
    }

    public NoRightToAccessException(Throwable cause) {
        super(cause);
    }

    protected NoRightToAccessException(String message, Throwable cause, boolean enableSuppression, boolean writableStackTrace) {
        super(message, cause, enableSuppression, writableStackTrace);
    }
}
