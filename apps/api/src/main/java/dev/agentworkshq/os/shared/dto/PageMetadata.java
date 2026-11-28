package dev.agentworkshq.os.shared.dto;

import org.springframework.data.domain.Page;

/** Pagination details of a list response. */
public record PageMetadata(int currentPage, int pageSize, int totalPages, long totalItems) {
    public static PageMetadata from(Page<?> page) {
        return new PageMetadata(page.getNumber(), page.getSize(),
                                page.getTotalPages(), page.getTotalElements());
    }
}
