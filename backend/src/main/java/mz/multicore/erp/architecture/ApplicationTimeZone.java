package mz.multicore.erp.architecture;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.TimeZone;

/**
 * The server's clock zone. Documents, cash sessions and reports store {@code LocalDateTime.now()} and
 * {@code LocalDate.now()}, which read the JVM default zone. The VPS container runs in UTC, so every time was two
 * hours behind Maputo, and between 00:00 and 02:00 a document took the previous day's date. The zone is set before
 * Spring starts, so the scheduler, the JDBC session (pgjdbc sends the JVM zone) and the logs all agree.
 * See docs/DEPLOY_VPS_SPEC.md, "Fuso horário".
 */
public final class ApplicationTimeZone {

    public static final String DEFAULT_ZONE = "Africa/Maputo";
    public static final String ENVIRONMENT_VARIABLE = "APP_TIME_ZONE";

    private ApplicationTimeZone() {
    }

    /** Sets the JVM default zone from {@value #ENVIRONMENT_VARIABLE}, or {@value #DEFAULT_ZONE} when unset. */
    public static ZoneId apply() {
        ZoneId zone = resolve(System.getenv(ENVIRONMENT_VARIABLE));
        TimeZone.setDefault(TimeZone.getTimeZone(zone));
        return zone;
    }

    /** A wrong zone stops the start: silently falling back to UTC is exactly the bug this class removes. */
    static ZoneId resolve(String configured) {
        String name = configured == null || configured.isBlank() ? DEFAULT_ZONE : configured.trim();
        try {
            return ZoneId.of(name);
        } catch (DateTimeException ex) {
            throw new IllegalStateException(ENVIRONMENT_VARIABLE + " inválido: '" + name
                    + "'. Use um fuso IANA, por exemplo " + DEFAULT_ZONE + ".", ex);
        }
    }
}
