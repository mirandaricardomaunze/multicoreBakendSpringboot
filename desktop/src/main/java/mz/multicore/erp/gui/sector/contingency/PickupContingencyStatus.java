package mz.multicore.erp.gui.sector.contingency;

/** Life cycle of an offline pickup slip in the local queue (SA-C20 §3.3). */
public enum PickupContingencyStatus {
    PENDING_SYNC("Por sincronizar"),
    SYNCED("Sincronizado"),
    REVIEW_NEEDED("Para rever");

    private final String label;

    PickupContingencyStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
