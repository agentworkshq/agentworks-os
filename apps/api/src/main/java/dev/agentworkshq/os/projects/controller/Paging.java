package dev.agentworkshq.os.projects.controller;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** Page parameters shared by the list endpoints. Lists are ordered from oldest to newest. */
final class Paging {

    static final String DEFAULT_PAGE = "0";
    static final String DEFAULT_SIZE = "10";
    static final int MAX_SIZE = 100;
    /** The last page whose position in the list still fits a 32-bit number. */
    static final int MAX_PAGE = Integer.MAX_VALUE / MAX_SIZE;

    private Paging() {
    }

    static Pageable of(int page, int size) {
        return PageRequest.of(page, size, Sort.by("id"));
    }
}
