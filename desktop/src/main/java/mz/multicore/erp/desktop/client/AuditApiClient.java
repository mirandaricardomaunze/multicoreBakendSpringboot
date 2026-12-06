package mz.multicore.erp.desktop.client;

import mz.multicore.erp.architecture.paging.PageResponse;
import mz.multicore.erp.modules.audit.dto.AuditLogDTO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Cliente HTTP para os registos de auditoria ({@code /api/audit}). Empresa vem do X-Company-Id. */
@Component
@Profile("desktop")
public class AuditApiClient {

    private final DesktopClientFactory clientFactory;

    public AuditApiClient(DesktopClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    /** {@code companyId} é ignorado — o servidor deriva-o do X-Company-Id. Mantido para o call site. */
    public List<AuditLogDTO> getLogsByCompany(Long companyId) {
        return clientFactory.authenticatedClient().getList("/api/audit/logs", AuditLogDTO.class);
    }

    /** Events of the active company that name one record, newest first (e.g. every event of FT-2026/2). */
    public List<AuditLogDTO> getLogsMentioning(String reference) {
        String ref = URLEncoder.encode(reference == null ? "" : reference, StandardCharsets.UTF_8);
        return clientFactory.authenticatedClient().getList("/api/audit/logs/reference?ref=" + ref, AuditLogDTO.class);
    }

    /** Uma página do registo, mais recente primeiro; {@code search} procura em todo o histórico. */
    @SuppressWarnings("unchecked")
    public PageResponse<AuditLogDTO> getLogPage(int page, int size, String search) {
        String q = search == null || search.isBlank() ? "" : "&q=" + URLEncoder.encode(search.trim(), StandardCharsets.UTF_8);
        return clientFactory.authenticatedClient().getGeneric("/api/audit/logs/page?page=" + page + "&size=" + size + q,
                PageResponse.class, AuditLogDTO.class);
    }
}
