package mz.multicore.erp.modules.comercial.model;

/**
 * Statuses of the customer Delivery Guide. Mirrors the lifecycle of the Transfer Guide
 * ({@code TransferStatus}): it starts pending and stock only leaves on approval.
 */
public enum DeliveryGuideStatus {

    PENDING_APPROVAL("Pendente de Aprovação"),
    APPROVED("Aprovada"),
    REJECTED("Rejeitada"),
    CANCELLED("Cancelada");

    private final String label;

    DeliveryGuideStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
