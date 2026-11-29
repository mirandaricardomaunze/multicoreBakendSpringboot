package mz.multicore.erp.modules.pickup.model;

/**
 * Status of a provisional pickup slip that the server refused when it was synchronised
 * ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.3–§3.4). Nothing is deleted automatically: management resolves it.
 */
public enum PickupContingencyIncidentStatus {
    REVIEW_NEEDED("Para rever"),
    RESOLVED("Resolvido");

    private final String label;

    PickupContingencyIncidentStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
