package com.poolfund.circle.exception;

import java.util.UUID;

public class MemberNotfoundException extends RuntimeException{
    public MemberNotfoundException(UUID userId, UUID circleId){
        super("User "+ userId + "is not a member of circle, "+ circleId);
    }
}
