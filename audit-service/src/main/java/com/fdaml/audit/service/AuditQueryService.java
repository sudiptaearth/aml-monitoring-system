package com.fdaml.audit.service;

import com.fdaml.audit.dto.AuditEventDto;
import com.fdaml.audit.dto.AuditSearchCriteria;
import com.fdaml.audit.dto.PageResponse;
import com.fdaml.audit.entity.AuditEventRecord;
import com.fdaml.audit.repository.AuditEventRepository;
import jakarta.persistence.criteria.Predicate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditQueryService {

    /** API sort names to entity fields; anything else falls back to newest first. */
    private static final Map<String, String> SORTABLE = Map.of(
            "timestamp", "eventTime", "actorId", "actorId", "action", "action", "outcome", "outcome");
    private static final int MAX_PAGE_SIZE = 100;

    private final AuditEventRepository repository;

    public AuditQueryService(AuditEventRepository repository) {
        this.repository = repository;
    }

    /**
     * @param restrictToActor when not null, only that actor's own records are returned (limited access)
     */
    @Transactional(readOnly = true)
    public PageResponse<AuditEventDto> search(AuditSearchCriteria c, String restrictToActor, int page, int size,
                                              String sortParam) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                sort(sortParam));
        Specification<AuditEventRecord> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (restrictToActor != null) {
                p.add(cb.equal(root.get("actorId"), restrictToActor));
            }
            if (notBlank(c.actorId())) {
                p.add(cb.equal(root.get("actorId"), c.actorId().trim()));
            }
            if (notBlank(c.action())) {
                p.add(cb.equal(root.get("action"), c.action().trim().toUpperCase()));
            }
            if (notBlank(c.entityId())) {
                p.add(cb.equal(root.get("entityId"), c.entityId().trim()));
            }
            if (notBlank(c.correlationId())) {
                p.add(cb.equal(root.get("correlationId"), c.correlationId().trim()));
            }
            if (notBlank(c.outcome())) {
                p.add(cb.equal(root.get("outcome"), c.outcome().trim().toUpperCase()));
            }
            if (c.timestampFrom() != null) {
                p.add(cb.greaterThanOrEqualTo(root.get("eventTime"),
                        c.timestampFrom().atStartOfDay().toInstant(ZoneOffset.UTC)));
            }
            if (c.timestampTo() != null) {
                p.add(cb.lessThan(root.get("eventTime"),
                        c.timestampTo().plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC)));
            }
            return cb.and(p.toArray(Predicate[]::new));
        };
        return PageResponse.of(repository.findAll(spec, pageable).map(AuditEventDto::from));
    }

    private static Sort sort(String sortParam) {
        Sort fallback = Sort.by(Sort.Order.desc("eventTime"), Sort.Order.desc("id"));
        if (sortParam == null || sortParam.isBlank()) {
            return fallback;
        }
        String[] parts = sortParam.split(",");
        String field = SORTABLE.get(parts[0].trim());
        if (field == null) {
            return fallback;
        }
        boolean asc = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim());
        return Sort.by(asc ? Sort.Order.asc(field) : Sort.Order.desc(field), Sort.Order.desc("id"));
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
