package com.poolfund.circle.exception;

import java.util.UUID;

public class CircleNotfoundException extends RuntimeException {
    public CircleNotfoundException(UUID circleId){
        super("Circle not found: " + circleId);
    }
}
