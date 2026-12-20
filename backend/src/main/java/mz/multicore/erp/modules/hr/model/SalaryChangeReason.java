package mz.multicore.erp.modules.hr.model;

/**
 * Why the salary changed. See docs/RH_COMPLETO_SPEC.md §B4.
 *
 * <p>The reason is mandatory because it is the only thing that distinguishes a raise from an error
 * correction, and two years from now, when someone asks why the pay went up in June, this
 * is what answers.
 */
public enum SalaryChangeReason {

    AUMENTO("Aumento"),
    PROMOCAO("Promoção"),
    REVISAO_ANUAL("Revisão anual"),
    ACORDO("Acordo"),
    CORRECCAO("Correcção"),
    /** Arose from the activation of a contract; the agreed salary became the one in force. */
    CONTRATO("Contrato");

    private final String label;

    SalaryChangeReason(String label) {
        this.label = label;
    }

    /** Rótulo em PT-MZ. O operador nunca vê o nome da constante. */
    public String getLabel() {
        return label;
    }
}
