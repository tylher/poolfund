package com.poolfund.user.exception;

public class NotfoundException extends RuntimeException{
    private String message;
    public NotfoundException(String message){
        super(message);
    }
}
