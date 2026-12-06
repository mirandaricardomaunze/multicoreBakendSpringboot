package mz.multicore.erp.modules.pickup.model;

/**
 * How management closed a refused provisional pickup slip ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.4).
 */
public enum PickupIncidentResolution {
    /** LV slip issued now against the same account, because the current balance covers it. */
    ACCEPTED("Aceite"),
    /** LV slips split between the original account and the account of a new invoice of the same client. */
    CHARGED_DIFFERENCE("Diferença cobrada"),
    /** Closed without slip: the material did not leave, or the loss is handled elsewhere. */
    VOIDED("Anulado");

    private final String label;

    PickupIncidentResolution(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
