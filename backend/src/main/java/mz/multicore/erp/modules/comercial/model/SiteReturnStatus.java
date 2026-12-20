package mz.multicore.erp.modules.comercial.model;

/** Status of an on-site return (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3). */
public enum SiteReturnStatus {

    PENDING_RECEIPT("A caminho do armazém"),
    RECEIVED("Recebida"),
    CANCELLED("Cancelada");

    private final String label;

    SiteReturnStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
