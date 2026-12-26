package mz.multicore.erp.modules.comercial.model;

/**
 * Why a credit note was issued.
 * Only {@link #RETURN} returns physical stock to the warehouse when approved —
 * the other reasons are purely financial adjustments.
 */
public enum CreditNoteReason {
    RETURN("Devolução de mercadoria"),       // returns stock to the warehouse
    DISCOUNT("Desconto comercial"),          // commercial discount after the invoice was issued
    ERROR("Correcção de fatura"),            // wrong amount or fiscal data
    CANCELLATION("Anulação da fatura");      // full cancellation of the invoice

    private final String label;

    CreditNoteReason(String label) {
        this.label = label;
    }

    /** Text printed on documents and written to the SAF-T file. */
    public String label() {
        return label;
    }
}
