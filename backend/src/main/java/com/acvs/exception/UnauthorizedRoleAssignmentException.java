package com.acvs.exception;

/**
 * Thrown when a caller attempts to self-assign a restricted role on public registration.
 */
public class UnauthorizedRoleAssignmentException extends RuntimeException {
    public UnauthorizedRoleAssignmentException(String message) {
        super(message);
    }
}
