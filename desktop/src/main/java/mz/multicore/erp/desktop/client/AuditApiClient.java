package mz.multicore.erp.desktop.client;

import mz.multicore.erp.architecture.paging.PageResponse;
import mz.multicore.erp.modules.audit.dto.AuditLogDTO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** HTTP client for audit records ({@code /api/audit}). The company comes from X-Company-Id. */
@Component
@Profile("desktop")
public class AuditApiClient {

    private final DesktopClientFactory clientFactory;

    public AuditApiClient(DesktopClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    /** {@code companyId} is ignored — the server derives it from X-Company-Id. Kept for the call site. */
    public List<AuditLogDTO> getLogsByCompany(Long companyId) {
        return clientFactory.authenticatedClient().getList("/api/audit/logs", AuditLogDTO.class);
    }

    /** Events of the active company that name one record, newest first (e.g. every event of FT-2026/2). */
    public List<AuditLogDTO> getLogsMentioning(String reference) {
        String ref = URLEncoder.encode(reference == null ? "" : reference, StandardCharsets.UTF_8);
        return clientFactory.authenticatedClient().getList("/api/audit/logs/reference?ref=" + ref, AuditLogDTO.class);
    }

    /** One page of the log, most recent first; {@code search} searches the entire history. */
    public PageResponse<AuditLogDTO> getLogPage(int page, int size, String search) {
        return fetchPage("/api/audit/logs/page", page, size, search);
    }

    /** Requests refused for lack of permission; the server answers 403 to anyone but the administrator. */
    public PageResponse<AuditLogDTO> getPermissionDenialPage(int page, int size, String search) {
        return fetchPage("/api/audit/permission-denials", page, size, search);
    }

    @SuppressWarnings("unchecked")
    private PageResponse<AuditLogDTO> fetchPage(String path, int page, int size, String search) {
        String q = search == null || search.isBlank() ? "" : "&q=" + URLEncoder.encode(search.trim(), StandardCharsets.UTF_8);
        return clientFactory.authenticatedClient().getGeneric(path + "?page=" + page + "&size=" + size + q,
                PageResponse.class, AuditLogDTO.class);
    }
}
