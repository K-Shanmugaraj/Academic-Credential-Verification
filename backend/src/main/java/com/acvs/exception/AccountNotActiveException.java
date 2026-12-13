package com.acvs.exception;

/**
 * Thrown when an unapproved or suspended account attempts to authenticate.
 */
public class AccountNotActiveException extends RuntimeException {
    public AccountNotActiveException(String message) {
        super(message);
    }
}
