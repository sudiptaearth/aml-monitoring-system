package com.fdaml.identity.entity;

/** Account status (§4.8). Only ACTIVE accounts can sign in. */
public enum UserStatus {
    ACTIVE, LOCKED, DISABLED
}
