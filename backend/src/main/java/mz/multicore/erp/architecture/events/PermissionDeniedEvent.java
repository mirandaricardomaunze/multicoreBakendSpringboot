package mz.multicore.erp.architecture.events;

import java.time.OffsetDateTime;

/**
 * A request was refused for lack of permission (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §4, AR-01): route policy,
 * permission guard, another company's data or segregation of duties. Security publishes it and does not know who
 * listens. It never carries the request body, the query string or any header value besides the company number.
 *
 * @param username   authenticated user, or {@code SYSTEM} when the request has no user session
 * @param role       profile in the company; empty when the user has no access to the requested company
 * @param companyId  company the request was made for, which may be one the user cannot access; {@code null} on
 *                   platform routes
 * @param method     HTTP method
 * @param path       route of the request with its record numbers; any other value typed in the address is left as the
 *                   name of the variable, for example {@code /api/users/{username}/role}
 * @param reason     message shown to the user
 * @param clientIp   address the request came from
 * @param occurredAt instant of the refusal
 */
public record PermissionDeniedEvent(
        String username,
        String role,
        Long companyId,
        String method,
        String path,
        String reason,
        String clientIp,
        OffsetDateTime occurredAt
) {}
