package com.example.emb.service.exception;

public class WritingErrorException extends ServiceException{
    public WritingErrorException() {
        super();
    }

    public WritingErrorException(String message) {
        super(message);
    }

    public WritingErrorException(String message, Throwable cause) {
        super(message, cause);
    }

    public WritingErrorException(Throwable cause) {
        super(cause);
    }

    protected WritingErrorException(String message, Throwable cause, boolean enableSuppression, boolean writableStackTrace) {
        super(message, cause, enableSuppression, writableStackTrace);
    }

}
