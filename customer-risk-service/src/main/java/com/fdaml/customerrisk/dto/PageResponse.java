package com.fdaml.customerrisk.dto;

import java.util.List;
import org.springframework.data.domain.Page;

/** Stable page shape for the portal: { content, totalElements, totalPages, number, size }. */
public record PageResponse<T>(List<T> content, long totalElements, int totalPages, int number, int size) {

    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getTotalElements(), page.getTotalPages(),
                page.getNumber(), page.getSize());
    }
}
