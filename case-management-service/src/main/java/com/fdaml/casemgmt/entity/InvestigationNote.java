package com.fdaml.casemgmt.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/** A note on a case. Notes are never edited; a correction is a new note. */
@Entity
@Immutable
@Table(name = "investigation_notes")
public class InvestigationNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_ref", nullable = false)
    private Long caseRef;

    @Column(name = "body", nullable = false, length = 4000)
    private String body;

    @Column(name = "author_id", nullable = false, length = 40)
    private String authorId;

    @Column(name = "author_name", nullable = false, length = 120)
    private String authorName;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected InvestigationNote() {
    }

    public InvestigationNote(Long caseRef, String body, String authorId, String authorName, Instant createdAt) {
        this.caseRef = caseRef;
        this.body = body;
        this.authorId = authorId;
        this.authorName = authorName;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getBody() {
        return body;
    }

    public String getAuthorId() {
        return authorId;
    }

    public String getAuthorName() {
        return authorName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
