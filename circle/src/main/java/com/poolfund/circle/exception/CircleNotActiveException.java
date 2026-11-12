package com.poolfund.circle.exception;

import com.poolfund.circle.enums.CircleStatus;

import java.util.UUID;

public class CircleNotActiveException extends RuntimeException{
    public CircleNotActiveException(UUID circleId, CircleStatus status){
        super("Circle " + circleId + "is" + status + " and no longer accept membership changes");
    }
}
