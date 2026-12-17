package mz.multicore.erp.architecture.version;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Version handshake between the desktop and the backend.
 *
 * <p><b>The problem it solves:</b> the desktop and the backend are the same codebase but live in
 * different places — the server updates today, the Beira store only two months from now. In that
 * interval the two halves speak different languages, and the symptom the operator sees is an
 * unexplained error in the middle of an invoice.
 *
 * <p>With this header, a client that is too old receives <b>426 Upgrade Required</b> and a
 * message saying what to do, instead of a mysterious 400 coming from a field that no longer exists.
 *
 * <p>A client <b>without</b> the header passes: these are old integrations and diagnostic
 * tools (curl, tests). Blocking whoever does not identify itself would break what already works today
 * for little gain — whoever wants to tighten this changes {@code app.client.require-version}.
 */
@Component
public class ClientVersionInterceptor implements HandlerInterceptor {

    /** Header that the desktop fills with its own version. */
    public static final String HEADER = "X-Client-Version";

    private final String minClientVersion;
    private final boolean requireVersion;
    private final ClientVersionRegistry registry;

    public ClientVersionInterceptor(
            @Value("${app.client.min-version:0.0.0}") String minClientVersion,
            @Value("${app.client.require-version:false}") boolean requireVersion,
            ClientVersionRegistry registry) {
        this.minClientVersion = minClientVersion;
        this.requireVersion = requireVersion;
        this.registry = registry;
    }

    /**
     * Records the version seen <b>after</b> the request, not in {@code preHandle}.
     *
     * <p>The reason is security: in {@code preHandle} there has been no authentication yet, so
     * anyone could fill the table with invented versions. Here it is already known who the user is and which
     * company they belong to — and only what got through the door is recorded.
     */
    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler,
                           org.springframework.web.servlet.ModelAndView modelAndView) {
        if (registry == null) return;
        String clientVersion = request.getHeader(HEADER);
        if (clientVersion == null || clientVersion.isBlank()) return;
        Long companyId = mz.multicore.erp.architecture.security.CurrentUserContext.findCurrentCompanyId();
        if (companyId == null) return;
        registry.record(companyId, clientVersion,
                mz.multicore.erp.architecture.security.CurrentUserContext.findCurrentUser() == null
                        ? null : mz.multicore.erp.architecture.security.CurrentUserContext.getUsername());
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String clientVersion = request.getHeader(HEADER);

        if (clientVersion == null || clientVersion.isBlank()) {
            if (!requireVersion) return true;
            reject(response, "Cliente sem versão declarada.");
            return false;
        }

        if (SemanticVersion.isOlderThan(clientVersion, minClientVersion)) {
            reject(response, String.format(
                    "Esta versão do programa (%s) já não é suportada por este servidor "
                            + "(mínima: %s). Actualize o programa para continuar.",
                    clientVersion.trim(), minClientVersion));
            return false;
        }
        return true;
    }

    /**
     * 426 (Upgrade Required) and not 400: a 400 says "your request is badly formed" and sends the technician
     * looking in the wrong place. A 426 says exactly what the problem is — the program is old.
     * The constant does not exist in {@code HttpServletResponse} (it only goes up to HTTP/1.1's 505).
     */
    public static final int SC_UPGRADE_REQUIRED = 426;

    /**
     * Writes the body <b>by hand</b> instead of using {@code sendError(code, message)}.
     *
     * <p>Verified live: {@code sendError} <b>discards the text</b> — the client received
     * {@code {"status":426,"error":"Upgrade Required"}} and the carefully worded message ("actualize o
     * programa", with the versions) never reached anyone. The alternative would be to turn on
     * {@code server.error.include-message=always}, but that would expose the internal messages of
     * <b>all</b> the system's errors to solve one case — too high a price.
     *
     * <p>The format mirrors that of {@code GlobalExceptionHandler} so the desktop reads it through the same
     * path ({@code DesktopApiClient.errorMessage} looks for the {@code message} field).
     */
    private void reject(HttpServletResponse response, String message) throws java.io.IOException {
        response.setStatus(SC_UPGRADE_REQUIRED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(String.format(
                "{\"status\":426,\"error\":\"Upgrade Required\",\"message\":\"%s\"}",
                message.replace("\"", "'")));
        response.getWriter().flush();
    }
}
