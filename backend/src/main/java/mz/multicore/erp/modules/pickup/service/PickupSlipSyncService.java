package mz.multicore.erp.modules.pickup.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.pickup.dto.IssuePickupRequest;
import mz.multicore.erp.modules.pickup.dto.MaterialPickupDTO;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Entry point of {@code POST /api/pickups/slips} ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.3).
 *
 * <p>An online slip goes straight to {@link PickupService#issue}. A provisional slip printed without
 * connection (key + offline time + issuer) is issued the same way; when a business rule refuses it, the slip
 * transaction rolls back (no LV, no balance change) and the refusal is kept, in its own transaction, as a
 * "Para rever" incident for management. Deliberately not transactional: the two outcomes commit separately.
 */
@Service
public class PickupSlipSyncService {

    private final PickupService pickupService;
    private final PickupContingencyIncidentService incidentService;

    public PickupSlipSyncService(PickupService pickupService, PickupContingencyIncidentService incidentService) {
        this.pickupService = pickupService;
        this.incidentService = incidentService;
    }

    public MaterialPickupDTO issue(IssuePickupRequest request) {
        if (!isProvisional(request)) return pickupService.issue(request);
        // Company and profile refusals are not slip refusals: they never become incidents.
        CurrentUserContext.requireCompany(request.companyId());
        PermissionGuard.requireSeller("sincronizar talão de levantamento provisório");
        String key = request.requestKey().trim();
        Optional<String> earlier = incidentService.refusal(request.companyId(), key);
        if (earlier.isPresent()) throw new BusinessRuleException(earlier.get());
        try {
            return pickupService.issue(request);
        } catch (BusinessRuleException refused) {
            throw new BusinessRuleException(recordIncident(request, key, refused.getMessage()));
        }
    }

    private String recordIncident(IssuePickupRequest request, String key, String reason) {
        try {
            return incidentService.record(request, reason);
        } catch (DataIntegrityViolationException concurrentResend) {
            return incidentService.refusal(request.companyId(), key)
                    .orElseThrow(() -> concurrentResend);
        }
    }

    private static boolean isProvisional(IssuePickupRequest request) {
        return request.offlineIssuedAt() != null && notBlank(request.offlineIssuedBy()) && notBlank(request.requestKey());
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
