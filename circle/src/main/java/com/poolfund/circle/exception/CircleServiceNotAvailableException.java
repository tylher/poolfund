package com.poolfund.circle.exception;

public class CircleServiceNotAvailableException extends RuntimeException {
    public CircleServiceNotAvailableException(String message, Throwable t){
        super(message,t);
    }
}
