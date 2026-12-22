package com.fdaml.identity.dto;

/** Why an administrator changed access. Codes, not free text, so the audit trail holds no personal narrative. */
public enum AdminChangeReason {
    JOINER, MOVER, LEAVER, ACCESS_REVIEW, UNLOCK_REQUEST, SECURITY_INCIDENT, CORRECTION
}
