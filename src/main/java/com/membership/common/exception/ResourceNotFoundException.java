package com.membership.common.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public static ResourceNotFoundException user(Long id) {
        return new ResourceNotFoundException("User not found: " + id);
    }

    public static ResourceNotFoundException plan(Long id) {
        return new ResourceNotFoundException("MembershipPlan not found: " + id);
    }

    public static ResourceNotFoundException tier(Long id) {
        return new ResourceNotFoundException("MembershipTier not found: " + id);
    }

    public static ResourceNotFoundException membership(Long userId) {
        return new ResourceNotFoundException("No active membership for userId: " + userId);
    }
}
