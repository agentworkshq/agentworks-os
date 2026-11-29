package dev.agentworkshq.os.shared.paging;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** Page parameters shared by the list endpoints. */
public final class Paging {

    public static final String DEFAULT_PAGE = "0";
    public static final String DEFAULT_SIZE = "10";
    public static final int MAX_SIZE = 100;
    /** The last page whose position in the list still fits a 32-bit number. */
    public static final int MAX_PAGE = Integer.MAX_VALUE / MAX_SIZE;

    private Paging() {
    }

    /** A page ordered from oldest to newest. */
    public static Pageable of(int page, int size) {
        return PageRequest.of(page, size, Sort.by("id"));
    }
}
