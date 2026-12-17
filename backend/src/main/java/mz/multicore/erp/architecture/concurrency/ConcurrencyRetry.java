package mz.multicore.erp.architecture.concurrency;

import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/**
 * Re-runs a write operation when it fails due to a <b>concurrency conflict</b>: optimistic lock
 * ({@code @Version} on stock/batch/treasury) or a pessimistic lock not acquired, with a short backoff.
 *
 * <p><b>Each attempt is a NEW transaction.</b> The {@code Supplier} must invoke a
 * {@code @Transactional} method <b>through the bean's proxy</b> (e.g. a controller calling the service),
 * never by self-invocation; this way the failed attempt rolls back completely before the next one starts.
 *
 * <p>It does not replace the existing locks (gapless pessimistic numbering, {@code @Version}); it is the
 * <b>safety net</b> for the rare case of two terminals writing the SAME row at the same instant
 * through a path that does not serialise. {@link ConcurrencyFailureException} is the common superclass of
 * transient failures (optimistic, pessimistic, deadlock); only those are retried; business or
 * integrity errors propagate immediately.
 */
@Component
public class ConcurrencyRetry {

    private static final int MAX_ATTEMPTS = 3;
    private static final long BASE_BACKOFF_MS = 40L;

    public <T> T run(Supplier<T> operation) {
        int attempt = 0;
        while (true) {
            attempt++;
            try {
                return operation.get();
            } catch (ConcurrencyFailureException conflict) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw conflict;
                }
                backoff(BASE_BACKOFF_MS * attempt);
            }
        }
    }

    private void backoff(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrompido durante o retry de concorrência.", ie);
        }
    }
}
