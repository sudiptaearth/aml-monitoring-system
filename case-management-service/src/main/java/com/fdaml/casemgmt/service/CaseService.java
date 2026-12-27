package com.fdaml.casemgmt.service;

import com.fdaml.casemgmt.config.CaseProperties;
import com.fdaml.casemgmt.config.CaseProperties.Assignee;
import com.fdaml.casemgmt.dto.AddEvidenceRequest;
import com.fdaml.casemgmt.dto.CaseCounts;
import com.fdaml.casemgmt.dto.CaseAnalytics;
import com.fdaml.casemgmt.dto.CaseDetail;
import com.fdaml.casemgmt.dto.CaseDetail.AllowedTransition;
import com.fdaml.casemgmt.dto.CaseSearchCriteria;
import com.fdaml.casemgmt.dto.CaseSummary;
import com.fdaml.casemgmt.dto.ChangeStatusRequest;
import com.fdaml.casemgmt.dto.CreateCaseRequest;
import com.fdaml.casemgmt.dto.CreateTaskRequest;
import com.fdaml.casemgmt.dto.PageResponse;
import com.fdaml.casemgmt.dto.RecordDecisionRequest;
import com.fdaml.casemgmt.dto.TaskReminder;
import com.fdaml.casemgmt.entity.CaseAlertLink;
import com.fdaml.casemgmt.entity.CaseAssignment;
import com.fdaml.casemgmt.entity.CaseDecision;
import com.fdaml.casemgmt.entity.CaseEvidence;
import com.fdaml.casemgmt.entity.CaseFile;
import com.fdaml.casemgmt.entity.CaseNotification;
import com.fdaml.casemgmt.entity.CaseStatus;
import com.fdaml.casemgmt.entity.CaseStatusChange;
import com.fdaml.casemgmt.entity.CaseTask;
import com.fdaml.casemgmt.entity.InvestigationNote;
import com.fdaml.casemgmt.events.CaseAudit;
import com.fdaml.casemgmt.events.CaseEvents;
import com.fdaml.casemgmt.repository.CaseAlertLinkRepository;
import com.fdaml.casemgmt.repository.CaseAssignmentRepository;
import com.fdaml.casemgmt.repository.CaseDecisionRepository;
import com.fdaml.casemgmt.repository.CaseEvidenceRepository;
import com.fdaml.casemgmt.repository.CaseFileRepository;
import com.fdaml.casemgmt.repository.CaseNotificationRepository;
import com.fdaml.casemgmt.repository.CaseStatusChangeRepository;
import com.fdaml.casemgmt.repository.CaseTaskRepository;
import com.fdaml.casemgmt.repository.InvestigationNoteRepository;
import com.fdaml.casemgmt.rules.CaseAccess;
import com.fdaml.casemgmt.rules.CaseTransition;
import com.fdaml.casemgmt.security.Actor;
import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.common.events.CaseAlertLinkedV1;
import com.fdaml.common.events.CaseStatusChangedV1;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Opens, assigns and moves cases (§8). Every change is audited; every refused change is audited as DENIED. */
@Service
public class CaseService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MIN_RATIONALE = 20;
    /** API sort names to entity fields; anything else falls back to most recently updated first. */
    private static final Map<String, String> SORTABLE = Map.of(
            "caseId", "id", "createdAt", "createdAt", "updatedAt", "updatedAt", "ownerName", "ownerName");

    private final CaseFileRepository cases;
    private final CaseAlertLinkRepository alertLinks;
    private final CaseAssignmentRepository assignments;
    private final CaseStatusChangeRepository statusChanges;
    private final InvestigationNoteRepository notes;
    private final CaseEvidenceRepository evidence;
    private final CaseDecisionRepository decisions;
    private final CaseNotificationRepository notifications;
    private final CaseTaskRepository tasks;
    private final CaseAudit audit;
    private final CaseEvents events;
    private final List<Assignee> assignees;
    private final Clock clock;

    public CaseService(CaseFileRepository cases, CaseAlertLinkRepository alertLinks,
                       CaseAssignmentRepository assignments, CaseStatusChangeRepository statusChanges,
                       InvestigationNoteRepository notes, CaseEvidenceRepository evidence,
                       CaseDecisionRepository decisions, CaseNotificationRepository notifications, CaseTaskRepository tasks,
                       CaseAudit audit, CaseEvents events,
                       CaseProperties properties, Clock clock) {
        this.cases = cases;
        this.alertLinks = alertLinks;
        this.assignments = assignments;
        this.statusChanges = statusChanges;
        this.notes = notes;
        this.evidence = evidence;
        this.decisions = decisions;
        this.notifications = notifications;
        this.tasks = tasks;
        this.audit = audit;
        this.events = events;
        this.assignees = properties.assignees();
        this.clock = clock;
    }

    public List<Assignee> assignees() {
        return assignees;
    }

    @Transactional(readOnly = true)
    public PageResponse<CaseSummary> search(Actor actor, CaseSearchCriteria c, int page, int size, String sort) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), sort(sort));
        return PageResponse.of(cases.findAll(matching(actor, c, !actor.isReviewer()), pageable).map(CaseSummary::from));
    }

    @Transactional(readOnly = true)
    public CaseCounts counts(Actor actor) {
        return new CaseCounts(
                count(actor, new CaseSearchCriteria(null, true, null, null, null)),
                count(actor, new CaseSearchCriteria(null, true, null, "unassigned", null)),
                count(actor, new CaseSearchCriteria(CaseStatus.PENDING_APPROVAL, null, null, null, null)),
                count(actor, new CaseSearchCriteria(null, false, null, null, null)),
                count(actor, new CaseSearchCriteria(null, true, null, "me", null)));
    }

    @Transactional(readOnly = true)
    public CaseAnalytics analytics() {
        Instant asOf = now();
        LocalDate today = asOf.atZone(ZoneOffset.UTC).toLocalDate();
        List<CaseAnalytics.Daily> daily = new ArrayList<>();
        for (int offset = 29; offset >= 0; offset--) {
            LocalDate date = today.minusDays(offset);
            Instant start = date.atStartOfDay().toInstant(ZoneOffset.UTC);
            Instant end = date.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
            daily.add(new CaseAnalytics.Daily(date, cases.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(start, end),
                    statusChanges.countByToStatusAndChangedAtGreaterThanEqualAndChangedAtLessThan(
                            CaseStatus.CLOSED_REVIEWED, start, end)));
        }
        Instant d7 = asOf.minus(7, ChronoUnit.DAYS);
        Instant d30 = asOf.minus(30, ChronoUnit.DAYS);
        Instant d90 = asOf.minus(90, ChronoUnit.DAYS);
        CaseStatus closed = CaseStatus.CLOSED_REVIEWED;
        var ageing = new CaseAnalytics.Ageing(cases.countByStatusNotAndCreatedAtGreaterThanEqual(closed, d7),
                cases.countByStatusNotAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(closed, d30, d7),
                cases.countByStatusNotAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(closed, d90, d30),
                cases.countByStatusNotAndCreatedAtLessThan(closed, d90));
        return new CaseAnalytics(asOf, daily, ageing);
    }

    /** Only analysts are limited to their own cases; the other roles that may see counts see all of them. */
    private long count(Actor actor, CaseSearchCriteria c) {
        return cases.count(matching(actor, c, actor.roles().contains(Actor.ANALYST) && !actor.isReviewer()));
    }

    @Transactional(readOnly = true)
    public CaseDetail get(Actor actor, String caseId) {
        return detail(actor, find(actor, caseId));
    }

    /** Repeating a request with the same idempotency key returns the case it already opened. */
    @Transactional
    public CaseDetail create(Actor actor, CreateCaseRequest request, String idempotencyKey) {
        if (idempotencyKey != null) {
            Optional<CaseFile> existing = cases.findByCreatedByAndIdempotencyKey(actor.userId(), idempotencyKey);
            if (existing.isPresent()) {
                return detail(actor, existing.get());
            }
        }
        if (request.alertId() != null) {
            alertLinks.findOpenCaseIds(request.alertId(), CaseStatus.CLOSED_REVIEWED).stream().findFirst()
                    .ifPresent(open -> {
                        throw new ApiException(ErrorCode.CONFLICT,
                                "Alert " + request.alertId() + " already has an open case: " + open);
                    });
        }
        Instant now = now();
        CaseFile c = cases.save(new CaseFile(request.title().trim(), request.customerId(), request.priority(),
                actor.userId(), actor.name(), idempotencyKey, now));
        c.assignCaseId("CASE-%d-%05d".formatted(now.atZone(ZoneOffset.UTC).getYear(), c.getId()));
        audit.changed(actor, CaseAudit.CASE_CREATED, c.getCaseId(), null);
        if (request.alertId() != null) {
            alertLinks.save(new CaseAlertLink(c.getId(), request.alertId(), actor.userId(), now));
            audit.alertLinked(actor, request.alertId());
            events.raise(c.getCaseId(), new CaseAlertLinkedV1(c.getCaseId(), request.alertId(), actor.userId(),
                    actor.name(), now));
        }
        return saved(actor, c);
    }

    @Transactional
    public CaseDetail assign(Actor actor, String caseId, String assigneeId, long version) {
        CaseFile c = find(actor, caseId);
        if (!CaseAccess.canAssign(actor, c)) {
            audit.denied(actor, CaseAudit.CASE_ASSIGNED, caseId);
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        requireCurrent(c, version);
        Assignee assignee = assignees.stream().filter(a -> a.userId().equals(assigneeId)).findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.BUSINESS_RULE_VIOLATION,
                        "Cases cannot be assigned to this user"));
        if (c.isOwnedBy(assigneeId)) {
            throw new ApiException(ErrorCode.BUSINESS_RULE_VIOLATION, "The case is already assigned to this user");
        }
        Instant now = now();
        c.assignTo(assignee.userId(), assignee.displayName(), now);
        assignments.save(new CaseAssignment(c.getId(), assignee.userId(), assignee.displayName(), actor.userId(),
                actor.name(), now));
        notifications.save(new CaseNotification(assignee.userId(), caseId, now));
        if (c.getStatus() == CaseStatus.NEW || c.getStatus() == CaseStatus.REOPENED) {
            move(actor, c, CaseStatus.ASSIGNED, null, null, now);
        }
        audit.changed(actor, CaseAudit.CASE_ASSIGNED, caseId, null);
        return saved(actor, c);
    }

    @Transactional
    public CaseDetail changeStatus(Actor actor, String caseId, ChangeStatusRequest request) {
        CaseFile c = find(actor, caseId);
        requireCurrent(c, request.version());
        CaseTransition transition = CaseTransition.find(c.getStatus(), request.toStatus())
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_CASE_TRANSITION));
        String action = CaseAudit.statusAction(transition.to());
        if (!CaseAccess.canMove(actor, c, transition, submittedBy(statusHistory(c)))) {
            audit.denied(actor, action, caseId);
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        String reasonCode = blankToNull(request.reasonCode());
        String rationale = blankToNull(request.rationale());
        boolean reasonValid = transition.reasonCodes().isEmpty()
                ? reasonCode == null : reasonCode != null && transition.reasonCodes().contains(reasonCode);
        if (!reasonValid) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "A listed reason is required for this change");
        }
        if (transition.rationaleRequired() && (rationale == null || rationale.length() < MIN_RATIONALE)) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED,
                    "A rationale of at least " + MIN_RATIONALE + " characters is required for this change");
        }
        move(actor, c, transition.to(), reasonCode, rationale, now());
        audit.changed(actor, action, caseId, reasonCode);
        return saved(actor, c);
    }

    @Transactional
    public CaseDetail addNote(Actor actor, String caseId, String body) {
        CaseFile c = find(actor, caseId);
        if (!CaseAccess.canAddNote(actor, c)) {
            audit.denied(actor, CaseAudit.CASE_NOTE_ADDED, caseId);
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        Instant now = now();
        notes.save(new InvestigationNote(c.getId(), body.trim(), actor.userId(), actor.name(), now));
        c.touch(now);
        audit.changed(actor, CaseAudit.CASE_NOTE_ADDED, caseId, null);
        return saved(actor, c);
    }

    @Transactional
    public CaseDetail addEvidence(Actor actor, String caseId, AddEvidenceRequest request) {
        CaseFile c = find(actor, caseId);
        if (!CaseAccess.canAddEvidence(actor, c)) {
            audit.denied(actor, CaseAudit.CASE_EVIDENCE_ADDED, caseId);
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        requireCurrent(c, request.version());
        Instant now = now();
        evidence.save(new CaseEvidence(c.getId(), request.fileName().trim(), request.externalReference(),
                request.declaredSha256().toLowerCase(java.util.Locale.ROOT), actor.userId(), actor.name(), now));
        c.touch(now);
        audit.changed(actor, CaseAudit.CASE_EVIDENCE_ADDED, caseId, null);
        return saved(actor, c);
    }

    @Transactional
    public CaseDetail createTask(Actor actor, String caseId, CreateTaskRequest request) {
        CaseFile c = find(actor, caseId);
        requireTaskPermission(actor, c, CaseAudit.CASE_TASK_CREATED);
        requireCurrent(c, request.version());
        if (request.dueAt().isBefore(Instant.parse("1970-01-01T00:00:01Z"))
                || request.dueAt().isAfter(Instant.parse("2038-01-19T03:14:07Z"))) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "Task due date must be between 1970 and 2038");
        }
        Instant now = now();
        tasks.save(new CaseTask(c.getId(), request.title().trim(), request.dueAt().truncatedTo(ChronoUnit.MICROS),
                actor.userId(), now));
        c.touch(now);
        audit.changed(actor, CaseAudit.CASE_TASK_CREATED, caseId, null);
        return saved(actor, c);
    }

    @Transactional
    public CaseDetail completeTask(Actor actor, String caseId, Long taskId, long version) {
        CaseFile c = find(actor, caseId);
        requireTaskPermission(actor, c, CaseAudit.CASE_TASK_COMPLETED);
        requireCurrent(c, version);
        CaseTask task = tasks.findByIdAndCaseRef(taskId, c.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (task.getCompletedAt() != null) {
            throw new ApiException(ErrorCode.CONFLICT, "The task is already complete");
        }
        Instant now = now();
        task.complete(actor.userId(), now);
        c.touch(now);
        audit.changed(actor, CaseAudit.CASE_TASK_COMPLETED, caseId, null);
        return saved(actor, c);
    }

    @Transactional(readOnly = true)
    public PageResponse<TaskReminder> reminders(Actor actor, int page, int size) {
        return PageResponse.of(tasks.reminders(actor.userId(), CaseStatus.CLOSED_REVIEWED, now(),
                PageRequest.of(Math.max(0, page), Math.clamp(size, 1, MAX_PAGE_SIZE))));
    }

    private void requireTaskPermission(Actor actor, CaseFile c, String action) {
        if (!canManageTasks(actor, c)) {
            audit.denied(actor, action, c.getCaseId());
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }

    private static boolean canManageTasks(Actor actor, CaseFile c) {
        return c.getOwnerId() != null && CaseAccess.canAddEvidence(actor, c);
    }

    @Transactional
    public CaseDetail recordDecision(Actor actor, String caseId, RecordDecisionRequest request) {
        CaseFile c = find(actor, caseId);
        if (!actor.isManager()) {
            audit.denied(actor, CaseAudit.CASE_DECISION_RECORDED, caseId);
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        if (c.getStatus() != CaseStatus.PENDING_APPROVAL) {
            throw new ApiException(ErrorCode.CONFLICT, "The case is not awaiting approval");
        }
        CaseStatusChange submission = latestSubmission(statusHistory(c))
                .orElseThrow(() -> new ApiException(ErrorCode.CONFLICT, "The approval submission was not found"));
        if (!CaseAccess.canRecordDecision(actor, c, submission.getChangedBy())) {
            audit.denied(actor, CaseAudit.CASE_DECISION_RECORDED, caseId);
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        requireCurrent(c, request.version());
        if (request.rationale().trim().length() < MIN_RATIONALE) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED,
                    "A rationale of at least " + MIN_RATIONALE + " characters is required");
        }
        if (decisions.existsBySubmissionRef(submission.getId())) {
            throw new ApiException(ErrorCode.CONFLICT, "A decision has already been recorded for this submission");
        }
        Instant now = now();
        decisions.save(new CaseDecision(c.getId(), submission.getId(), request.decision(), request.rationale().trim(),
                actor.userId(), actor.name(), now));
        c.touch(now);
        audit.changed(actor, CaseAudit.CASE_DECISION_RECORDED, caseId, request.decision().name());
        return saved(actor, c);
    }

    /** A case the user may not see answers 404, the same as one that does not exist (§13). */
    private CaseFile find(Actor actor, String caseId) {
        return cases.findByCaseId(caseId).filter(c -> CaseAccess.canView(actor, c))
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
    }

    private static void requireCurrent(CaseFile c, long version) {
        if (c.getVersion() != version) {
            throw new ApiException(ErrorCode.CONFLICT, "The case was changed by someone else. Reload and try again");
        }
    }

    private void move(Actor actor, CaseFile c, CaseStatus to, String reasonCode, String rationale, Instant now) {
        statusChanges.save(new CaseStatusChange(c.getId(), c.getStatus(), to, reasonCode, rationale, actor.userId(),
                actor.name(), now));
        events.raise(c.getCaseId(), new CaseStatusChangedV1(c.getCaseId(), c.getStatus().name(), to.name(),
                actor.userId(), actor.name(), reasonCode, now));
        c.moveTo(to, now);
    }

    /** Flushes first so the returned version is the one the next change must send. */
    private CaseDetail saved(Actor actor, CaseFile c) {
        return detail(actor, cases.saveAndFlush(c));
    }

    private CaseDetail detail(Actor actor, CaseFile c) {
        List<CaseStatusChange> history = statusHistory(c);
        Optional<CaseStatusChange> submission = latestSubmission(history);
        String submittedBy = submission.map(CaseStatusChange::getChangedBy).orElse(null);
        List<AllowedTransition> allowed = CaseTransition.from(c.getStatus()).stream()
                .filter(t -> CaseAccess.canMove(actor, c, t, submittedBy)).map(AllowedTransition::from).toList();
        List<CaseDecision> recordedDecisions = decisions.findByCaseRefOrderById(c.getId());
        boolean alreadyDecided = submission.isPresent() && recordedDecisions.stream()
                .anyMatch(d -> d.getSubmissionRef().equals(submission.get().getId()));
        return new CaseDetail(CaseSummary.from(c), alertLinks.findByCaseRefOrderById(c.getId()),
                assignments.findByCaseRefOrderById(c.getId()), history, notes.findByCaseRefOrderById(c.getId()),
                CaseAccess.canAssign(actor, c), CaseAccess.canAddNote(actor, c), allowed,
                evidence.findByCaseRefOrderById(c.getId()), recordedDecisions, CaseAccess.canAddEvidence(actor, c),
                CaseAccess.canRecordDecision(actor, c, submittedBy) && !alreadyDecided,
                tasks.findByCaseRefOrderByDueAtAscIdAsc(c.getId()), canManageTasks(actor, c));
    }

    private List<CaseStatusChange> statusHistory(CaseFile c) {
        return statusChanges.findByCaseRefOrderById(c.getId());
    }

    private static String submittedBy(List<CaseStatusChange> history) {
        return latestSubmission(history).map(CaseStatusChange::getChangedBy).orElse(null);
    }

    private static Optional<CaseStatusChange> latestSubmission(List<CaseStatusChange> history) {
        return history.reversed().stream().filter(h -> h.getToStatus() == CaseStatus.PENDING_APPROVAL).findFirst();
    }

    private static Specification<CaseFile> matching(Actor actor, CaseSearchCriteria c, boolean ownOnly) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (ownOnly) {
                p.add(cb.or(cb.isNull(root.get("ownerId")), cb.equal(root.get("ownerId"), actor.userId()),
                        cb.equal(root.get("createdBy"), actor.userId())));
            }
            if (c.status() != null) {
                p.add(cb.equal(root.get("status"), c.status()));
            }
            if (c.open() != null) {
                p.add(c.open() ? cb.notEqual(root.get("status"), CaseStatus.CLOSED_REVIEWED)
                        : cb.equal(root.get("status"), CaseStatus.CLOSED_REVIEWED));
            }
            if (c.priority() != null) {
                p.add(cb.equal(root.get("priority"), c.priority()));
            }
            String owner = blankToNull(c.owner());
            if ("unassigned".equals(owner)) {
                p.add(cb.isNull(root.get("ownerId")));
            } else if (owner != null) {
                p.add(cb.equal(root.get("ownerId"), "me".equals(owner) ? actor.userId() : owner));
            }
            String alertId = blankToNull(c.alertId());
            if (alertId != null) {
                Subquery<Long> linked = query.subquery(Long.class);
                Root<CaseAlertLink> link = linked.from(CaseAlertLink.class);
                linked.select(link.get("caseRef")).where(cb.equal(link.get("alertId"), alertId));
                p.add(root.get("id").in(linked));
            }
            return cb.and(p.toArray(Predicate[]::new));
        };
    }

    private static Sort sort(String sortParam) {
        String[] parts = sortParam == null ? new String[] {""} : sortParam.split(",");
        String field = SORTABLE.get(parts[0].trim());
        if (field == null) {
            return Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"));
        }
        boolean asc = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim());
        return Sort.by(asc ? Sort.Order.asc(field) : Sort.Order.desc(field), Sort.Order.desc("id"));
    }

    /** Column precision is microseconds; truncating keeps responses equal to what is stored. */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
