package mz.multicore.erp.architecture.security;

import mz.multicore.erp.architecture.format.DisplayCounts;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Brute-force guard on login:
 * 1. User level: after {@code maxAttempts} (default 5) consecutive failures for a user,
 *    locks the user out for {@code lockoutMinutes} (default 15).
 * 2. Source IP level: after {@code maxIpAttempts} (default 30) failures from the same IP,
 *    locks the IP out for {@code lockoutMinutes}.
 * A successful login clears only the user's counter: the IP's counter expires on its own, so that a valid
 * account cannot be used to wipe the attempts made against other accounts.
 */
@Component
public class LoginRateLimiter {

    private static final int MAX_TRACKED_KEYS = 10_000;

    private final int maxAttempts;
    private final int maxIpAttempts;
    private final Duration lockout;
    private final Clock clock;
    private final int maxTrackedKeys;
    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    @org.springframework.beans.factory.annotation.Autowired
    public LoginRateLimiter(
            @Value("${security.login.max-attempts:5}") int maxAttempts,
            @Value("${security.login.lockout-minutes:15}") int lockoutMinutes,
            @Value("${security.login.max-ip-attempts:30}") int maxIpAttempts
    ) {
        this(maxAttempts, lockoutMinutes, maxIpAttempts, Clock.systemUTC());
    }

    public LoginRateLimiter(int maxAttempts, int lockoutMinutes) {
        this(maxAttempts, lockoutMinutes, 30, Clock.systemUTC());
    }

    public LoginRateLimiter(int maxAttempts, int lockoutMinutes, int maxIpAttempts, Clock clock) {
        this(maxAttempts, lockoutMinutes, maxIpAttempts, clock, MAX_TRACKED_KEYS);
    }

    LoginRateLimiter(int maxAttempts, int lockoutMinutes, int maxIpAttempts, Clock clock,
                     int maxTrackedKeys) {
        this.maxAttempts = Math.max(1, maxAttempts);
        this.lockout = Duration.ofMinutes(Math.max(1, lockoutMinutes));
        this.maxIpAttempts = Math.max(5, maxIpAttempts);
        this.clock = clock != null ? clock : Clock.systemUTC();
        this.maxTrackedKeys = Math.max(2, maxTrackedKeys);
    }

    /** Throws if the user or the IP is locked out due to too many failed attempts. */
    public void checkAllowed(String username, String clientIp) {
        Instant now = clock.instant();

        // 1. IP-level check
        if (clientIp != null && !clientIp.isBlank()) {
            Attempt ipAttempt = attempts.get(ipKey(clientIp));
            if (ipAttempt != null && ipAttempt.lockedUntil != null && now.isBefore(ipAttempt.lockedUntil)) {
                long mins = Duration.between(now, ipAttempt.lockedUntil).toMinutes() + 1;
                throw new BusinessRuleException(
                        "Demasiadas tentativas de autenticação a partir deste endereço IP. Tente novamente em " + DisplayCounts.of(mins, "minuto", "minutos") + ".");
            }
        }

        // 2. User-level check
        Attempt userAttempt = attempts.get(userKey(username, clientIp));
        if (userAttempt != null && userAttempt.lockedUntil != null && now.isBefore(userAttempt.lockedUntil)) {
            long mins = Duration.between(now, userAttempt.lockedUntil).toMinutes() + 1;
            throw new BusinessRuleException(
                    "Demasiadas tentativas falhadas. Tente novamente em " + DisplayCounts.of(mins, "minuto", "minutos") + ".");
        }
    }

    /** Retrocompatível: verificação apenas por username. */
    public void checkAllowed(String username) {
        checkAllowed(username, null);
    }

    /** Records a failed attempt for the user and for the IP. Locks out when the limit is reached. */
    public synchronized void recordFailure(String username, String clientIp) {
        Instant now = clock.instant();
        prune(now);

        // The per-user-and-origin limit does not let one origin lock out another.
        attempts.compute(userKey(username, clientIp), (k, a) -> {
            if (a == null || !now.isBefore(a.lastSeen.plus(lockout))) {
                a = new Attempt();
            }
            a.count++;
            a.lastSeen = now;
            if (a.count >= maxAttempts) {
                a.lockedUntil = now.plus(lockout);
            }
            return a;
        });

        // Falha no IP
        if (clientIp != null && !clientIp.isBlank()) {
            attempts.compute(ipKey(clientIp), (k, a) -> {
                if (a == null || !now.isBefore(a.lastSeen.plus(lockout))) {
                    a = new Attempt();
                }
                a.count++;
                a.lastSeen = now;
                if (a.count >= maxIpAttempts) {
                    a.lockedUntil = now.plus(lockout);
                }
                return a;
            });
        }
        prune(now);
    }

    /** Retrocompatível: registo de falha apenas por username. */
    public void recordFailure(String username) {
        recordFailure(username, null);
    }

    /** Successful login → clears the user's counter; the IP's counter is kept. */
    public void recordSuccess(String username, String clientIp) {
        attempts.remove(userKey(username, clientIp));
    }

    /** Retrocompatível: registo de sucesso apenas por username. */
    public void recordSuccess(String username) {
        recordSuccess(username, null);
    }

    private static String userKey(String username, String clientIp) {
        return "user:" + (username == null ? "" : username.trim().toLowerCase(java.util.Locale.ROOT))
                + ":" + (clientIp == null || clientIp.isBlank() ? "local" : clientIp.trim());
    }

    private static String ipKey(String clientIp) {
        return "ip:" + (clientIp == null ? "" : clientIp.trim().toLowerCase());
    }

    private static final class Attempt {
        int count;
        Instant lockedUntil;
        Instant lastSeen = Instant.EPOCH;
    }

    private void prune(Instant now) {
        attempts.entrySet().removeIf(entry -> !now.isBefore(entry.getValue().lastSeen.plus(lockout)));
        while (attempts.size() > maxTrackedKeys) {
            attempts.entrySet().stream()
                    .min(Comparator.comparing(entry -> entry.getValue().lastSeen))
                    .ifPresent(entry -> attempts.remove(entry.getKey(), entry.getValue()));
        }
    }

    int trackedKeys() {
        return attempts.size();
    }
}
