package com.poolfund.circle.exception;

import java.util.UUID;

public class OwnerCannotLeaveException extends RuntimeException{
    public OwnerCannotLeaveException(UUID cirleId){
        super("The owner cannot leave circle, "+ cirleId + ", cancel the circle instead");
    }
}
