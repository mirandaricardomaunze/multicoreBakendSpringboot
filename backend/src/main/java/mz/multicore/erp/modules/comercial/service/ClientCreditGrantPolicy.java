package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.PermissionDeniedException;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.comercial.dto.SaveClientRequest;

import java.math.BigDecimal;

/**
 * Credit is a credit-control decision (2026-12-26): a seller registers a client, a manager or an administrator grants
 * it credit. A seller's request with a credit limit or a payment term is refused; without them the client starts at
 * cash payment with a zero limit, because a null limit means unlimited credit.
 */
final class ClientCreditGrantPolicy {

    private ClientCreditGrantPolicy() {
    }

    /** The credit limit to store for a new client, refusing a seller who tries to grant credit. */
    static BigDecimal creditLimitForNewClient(SaveClientRequest request) {
        if (PermissionGuard.isManagerOrAdmin()) {
            return request.creditLimit();
        }
        boolean grantsCredit = request.creditLimit() != null && request.creditLimit().signum() > 0;
        if (grantsCredit || request.effectivePaymentTermsDays() > 0) {
            throw new PermissionDeniedException("dar crédito nem prazo de pagamento a um cliente", PermissionGuard.MANAGER_OR_ADMIN);
        }
        return BigDecimal.ZERO;
    }
}
