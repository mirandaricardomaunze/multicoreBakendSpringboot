package mz.multicore.erp.desktop.client;

import mz.multicore.erp.modules.approvals.dto.ApprovalActionDTO;
import mz.multicore.erp.modules.approvals.dto.ApprovalRequestDTO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * HTTP client for the approvals queue ({@code /api/approvals}). Mirrors the pattern of
 * {@link ComercialApiClient}: typed methods over the {@link DesktopClientFactory}, which
 * attaches the token and the {@code X-Company-Id} of the active session to each request.
 */
@Component
@Profile("desktop")
public class ApprovalApiClient {

    private final DesktopClientFactory clientFactory;

    public ApprovalApiClient(DesktopClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    public List<ApprovalRequestDTO> getPendingRequests() {
        return clientFactory.authenticatedClient().getList("/api/approvals/pending", ApprovalRequestDTO.class);
    }

    public List<ApprovalRequestDTO> getAllRequests() {
        return clientFactory.authenticatedClient().getList("/api/approvals", ApprovalRequestDTO.class);
    }

    public ApprovalRequestDTO approveRequest(Long id, String comments) {
        return clientFactory.authenticatedClient().post(
                "/api/approvals/" + id + "/approve", new ApprovalActionDTO(comments), ApprovalRequestDTO.class);
    }

    public ApprovalRequestDTO rejectRequest(Long id, String reason) {
        return clientFactory.authenticatedClient().post(
                "/api/approvals/" + id + "/reject", new ApprovalActionDTO(reason), ApprovalRequestDTO.class);
    }
}
