package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.PermissionDeniedException;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.comercial.dto.SaveClientRequest;
import mz.multicore.erp.modules.comercial.model.Client;

import java.math.BigDecimal;

/**
 * Credit is a credit-control decision (2026-12-26): it needs the {@code clients.grantCredit} permission, which a seller
 * does not have. Without it, a new client starts at cash payment with a zero limit, because a null limit means unlimited
 * credit, and the terms of an existing client stay as they are.
 */
final class ClientCreditGrantPolicy {

    private ClientCreditGrantPolicy() {
    }

    /** The credit limit to store for a new client, refusing whoever grants credit without the permission. */
    static BigDecimal creditLimitForNewClient(SaveClientRequest request) {
        if (PermissionGuard.mayGrantCredit()) {
            return request.creditLimit();
        }
        boolean grantsCredit = request.creditLimit() != null && request.creditLimit().signum() > 0;
        if (grantsCredit || request.effectivePaymentTermsDays() > 0) {
            throw new PermissionDeniedException("dar crédito nem prazo de pagamento a um cliente", PermissionGuard.MANAGER_OR_ADMIN);
        }
        return BigDecimal.ZERO;
    }

    /** The other details of a client may change without the permission; its limit and payment term may not. */
    static void requireMayChangeCredit(Client client, SaveClientRequest request) {
        boolean changesCredit = !sameLimit(client.getCreditLimit(), request.creditLimit())
                || client.effectivePaymentTermsDays() != request.effectivePaymentTermsDays();
        if (changesCredit && !PermissionGuard.mayGrantCredit()) {
            throw new PermissionDeniedException("alterar o limite de crédito nem o prazo de pagamento de um cliente",
                    PermissionGuard.MANAGER_OR_ADMIN);
        }
    }

    /** By value, whatever the scale; no limit only equals no limit. */
    static boolean sameLimit(BigDecimal one, BigDecimal other) {
        return one == null || other == null ? one == other : one.compareTo(other) == 0;
    }
}
