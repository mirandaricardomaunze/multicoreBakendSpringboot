package mz.multicore.erp.desktop.client;

import mz.multicore.erp.modules.audit.dto.AuditLogDTO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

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
        String ref = java.net.URLEncoder.encode(reference == null ? "" : reference, java.nio.charset.StandardCharsets.UTF_8);
        return clientFactory.authenticatedClient().getList("/api/audit/logs/reference?ref=" + ref, AuditLogDTO.class);
    }
}
