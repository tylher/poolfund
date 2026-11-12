package com.poolfund.circle.exception;

import java.util.UUID;

public class AlreadyMemberException extends RuntimeException{
    public AlreadyMemberException(UUID userId, UUID circleId){
        super("User " + userId + " is already a member of circle " + circleId);
    }
}
