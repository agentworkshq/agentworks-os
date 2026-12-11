package dev.agentworkshq.os.projects.dto;

import org.springframework.data.domain.Page;

/**
 * Pagination details of a goal list. {@code healthFilterTruncated} is true when a health filter was
 * applied to only the first goals of the product, because the product has more goals than the filter reads.
 * It is always false when no health filter is used.
 */
public record GoalListMetadata(int currentPage, int pageSize, int totalPages, long totalItems,
                               boolean healthFilterTruncated) {

    public static GoalListMetadata from(Page<?> page, boolean healthFilterTruncated) {
        return new GoalListMetadata(page.getNumber(), page.getSize(), page.getTotalPages(),
                page.getTotalElements(), healthFilterTruncated);
    }
}
