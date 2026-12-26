package mz.multicore.erp.modules.comercial.model;

/** Reason a debit note was issued. Debit notes never move stock. */
public enum DebitNoteReason {
    FREIGHT("Frete / portes"),
    SURCHARGE("Encargos adicionais"),        // late interest, fees
    CORRECTION("Correcção de valor"),        // amount corrected upwards
    OTHER("Outro");

    private final String label;

    DebitNoteReason(String label) {
        this.label = label;
    }

    /** Text printed on documents and written to the SAF-T file. */
    public String label() {
        return label;
    }
}
