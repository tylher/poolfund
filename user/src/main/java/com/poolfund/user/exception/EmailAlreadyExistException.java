package com.poolfund.user.exception;

public class EmailAlreadyExistException extends RuntimeException{
    public EmailAlreadyExistException(String email){
        super("Email already registered: "+email);
    }
}
