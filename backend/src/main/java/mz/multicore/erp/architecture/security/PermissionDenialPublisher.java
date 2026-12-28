package mz.multicore.erp.architecture.security;

import jakarta.servlet.http.HttpServletRequest;
import mz.multicore.erp.architecture.events.PermissionDeniedEvent;
import mz.multicore.erp.architecture.exception.CompanyAccessDeniedException;
import mz.multicore.erp.architecture.exception.PermissionDeniedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;

/**
 * Announces refused requests as {@link PermissionDeniedEvent} (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §4). Must be
 * called while {@link CurrentUserContext} still holds the user of the request. A failing listener is logged and never
 * changes the answer to the user.
 */
@Component
public class PermissionDenialPublisher {

    private static final Logger log = LoggerFactory.getLogger(PermissionDenialPublisher.class);

    private final ApplicationEventPublisher events;
    private final ClientIpResolver clientIpResolver;

    public PermissionDenialPublisher(ApplicationEventPublisher events, ClientIpResolver clientIpResolver) {
        this.events = events;
        this.clientIpResolver = clientIpResolver;
    }

    /** Publishes only when {@code failure} is a lack of permission; any other error is ignored. */
    public void publishIfDenied(HttpServletRequest request, Exception failure) {
        if (failure instanceof PermissionDeniedException || failure instanceof CompanyAccessDeniedException) {
            publish(request, failure.getMessage());
        }
    }

    public void publish(HttpServletRequest request, String reason) {
        try {
            CurrentUserContext.UserSession user = CurrentUserContext.getCurrentUser();
            events.publishEvent(new PermissionDeniedEvent(user.username(), user.role(), companyOf(request),
                    request.getMethod(), PermissionDenialPath.of(request), reason,
                    clientIpResolver.resolve(request), OffsetDateTime.now()));
        } catch (RuntimeException ex) {
            log.error("Falha ao anunciar uma recusa de permissão", ex);
        }
    }

    /** Before the user is let into a company there is no active one: the requested company is in the header. */
    private static Long companyOf(HttpServletRequest request) {
        Long activeCompanyId = CurrentUserContext.findCurrentCompanyId();
        if (activeCompanyId != null) {
            return activeCompanyId;
        }
        String requested = request.getHeader("X-Company-Id");
        try {
            return requested == null || requested.isBlank() ? null : Long.valueOf(requested);
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }
}
