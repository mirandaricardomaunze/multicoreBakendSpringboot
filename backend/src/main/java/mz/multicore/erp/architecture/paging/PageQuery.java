package mz.multicore.erp.architecture.paging;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * Normalisation of pagination parameters coming from HTTP.
 *
 * <p><b>Single source</b> of the limits: a client asking for {@code size=1000000} must not force the
 * server to materialise the whole table — that was exactly the problem pagination came to
 * solve. A negative page is 0; an out-of-range size is clamped to [1, {@value #MAX_SIZE}].
 */
public final class PageQuery {

    /** Default size — one table page on the desktop. */
    public static final int DEFAULT_SIZE = 50;

    /** Hard ceiling. Above this the request is clamped, not refused. */
    public static final int MAX_SIZE = 200;

    private PageQuery() {}

    public static Pageable of(Integer page, Integer size) {
        int safePage = page == null || page < 0 ? 0 : page;
        int safeSize = size == null || size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        return PageRequest.of(safePage, safeSize);
    }
}
