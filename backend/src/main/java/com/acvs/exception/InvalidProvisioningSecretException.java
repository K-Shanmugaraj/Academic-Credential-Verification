package com.acvs.exception;

/**
 * Thrown when controlled provisioning secret verification fails or is disabled.
 */
public class InvalidProvisioningSecretException extends RuntimeException {
    public InvalidProvisioningSecretException(String message) {
        super(message);
    }
}
