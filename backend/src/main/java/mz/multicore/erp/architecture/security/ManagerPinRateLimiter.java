package mz.multicore.erp.architecture.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Active security guard against brute force on manager/supervisor PIN verification (4 digits).
 *
 * <p>After {@code maxAttempts} (default: 3) consecutive failed attempts for a company/origin,
 * blocks further attempts for {@code lockoutMinutes} (default: 5 minutes).
 * A correct PIN immediately clears the failure counter.
 */
@Component
public class ManagerPinRateLimiter {

    private final int maxAttempts;
    private final Duration lockout;
    private final Clock clock;
    private final Map<String, PinAttempt> attempts = new ConcurrentHashMap<>();

    @org.springframework.beans.factory.annotation.Autowired
    public ManagerPinRateLimiter(
            @Value("${security.pin.max-attempts:3}") int maxAttempts,
            @Value("${security.pin.lockout-minutes:5}") int lockoutMinutes
    ) {
        this(maxAttempts, lockoutMinutes, Clock.systemUTC());
    }

    public ManagerPinRateLimiter(int maxAttempts, int lockoutMinutes, Clock clock) {
        this.maxAttempts = Math.max(1, maxAttempts);
        this.lockout = Duration.ofMinutes(Math.max(1, lockoutMinutes));
        this.clock = clock != null ? clock : Clock.systemUTC();
    }

    /**
     * Checks whether the company and source IP context is currently locked out.
     * Returns the remaining lockout minutes, or 0 if allowed.
     */
    public long getRemainingLockMinutes(Long companyId, String clientIp) {
        PinAttempt attempt = attempts.get(buildKey(companyId, clientIp));
        if (attempt != null && attempt.lockedUntil != null) {
            Instant now = clock.instant();
            if (now.isBefore(attempt.lockedUntil)) {
                return Duration.between(now, attempt.lockedUntil).toMinutes() + 1;
            }
        }
        return 0;
    }

    /**
     * Retorna true se estiver sob bloqueio ativo.
     */
    public boolean isLocked(Long companyId, String clientIp) {
        return getRemainingLockMinutes(companyId, clientIp) > 0;
    }

    /**
     * Records a failed PIN attempt. When the limit is reached, activates the lockout.
     */
    public void recordFailure(Long companyId, String clientIp) {
        attempts.compute(buildKey(companyId, clientIp), (k, attempt) -> {
            Instant now = clock.instant();
            if (attempt == null || (attempt.lockedUntil != null && now.isAfter(attempt.lockedUntil))) {
                attempt = new PinAttempt();
            }
            attempt.count++;
            if (attempt.count >= maxAttempts) {
                attempt.lockedUntil = now.plus(lockout);
            }
            return attempt;
        });
    }

    /**
     * PIN correto: limpa o contador e cancela qualquer bloqueio prévio.
     */
    public void recordSuccess(Long companyId, String clientIp) {
        attempts.remove(buildKey(companyId, clientIp));
    }

    private static String buildKey(Long companyId, String clientIp) {
        String comp = companyId != null ? companyId.toString() : "global";
        String ip = (clientIp != null && !clientIp.isBlank()) ? clientIp.trim() : "local";
        return "pin:" + comp + ":" + ip;
    }

    private static final class PinAttempt {
        int count;
        Instant lockedUntil;
    }
}
