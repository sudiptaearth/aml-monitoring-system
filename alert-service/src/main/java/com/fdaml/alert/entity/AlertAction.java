package com.fdaml.alert.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/** One step in the life of an alert after it was raised. Never edited. */
@Entity
@Immutable
@Table(name = "alert_actions")
public class AlertAction {

    public enum Type {
        ASSIGNED, CLOSED_FALSE_POSITIVE, CLOSED_NO_CONCERN, LINKED_TO_CASE, CASE_CLOSED, CASE_REOPENED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "alert_id", nullable = false)
    private Long alertId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 40)
    private Type action;

    /** The new owner, the reason for closing, or the case id, depending on the action. */
    @Column(name = "detail", length = 2000)
    private String detail;

    @Column(name = "actor_id", nullable = false, length = 80)
    private String actorId;

    @Column(name = "actor_name", nullable = false, length = 120)
    private String actorName;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AlertAction() {
    }

    public AlertAction(Long alertId, Type action, String detail, String actorId, String actorName, Instant createdAt) {
        this.alertId = alertId;
        this.action = action;
        this.detail = detail;
        this.actorId = actorId;
        this.actorName = actorName;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Type getAction() {
        return action;
    }

    public String getDetail() {
        return detail;
    }

    public String getActorName() {
        return actorName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
