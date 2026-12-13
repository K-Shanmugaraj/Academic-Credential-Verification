package com.acvs.entity;

/**
 * Account lifecycle states enforcing controlled provisioning and administrative moderation.
 */
public enum AccountStatus {
    ACTIVE,
    PENDING_APPROVAL,
    REJECTED,
    SUSPENDED
}
