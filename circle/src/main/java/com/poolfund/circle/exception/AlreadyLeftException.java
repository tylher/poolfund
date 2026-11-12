package com.poolfund.circle.exception;

import java.util.UUID;

public class AlreadyLeftException extends RuntimeException{
    public AlreadyLeftException(UUID userId, UUID circleId){
        super("User "+userId+" has already left circle, "+circleId);
    }
}
