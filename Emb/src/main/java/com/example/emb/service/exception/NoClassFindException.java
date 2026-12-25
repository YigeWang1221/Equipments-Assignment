package com.example.emb.service.exception;

public class NoClassFindException extends ServiceException{
    public NoClassFindException() {
        super();
    }

    public NoClassFindException(String message) {
        super(message);
    }

    public NoClassFindException(String message, Throwable cause) {
        super(message, cause);
    }

    public NoClassFindException(Throwable cause) {
        super(cause);
    }

    protected NoClassFindException(String message, Throwable cause, boolean enableSuppression, boolean writableStackTrace) {
        super(message, cause, enableSuppression, writableStackTrace);
    }
}
