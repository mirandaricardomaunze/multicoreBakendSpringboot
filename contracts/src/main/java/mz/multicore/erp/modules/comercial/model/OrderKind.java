package mz.multicore.erp.modules.comercial.model;

/**
 * Which <b>flow</b> this order follows — declared at creation and stored on the document.
 *
 * <p>The system has had two order circuits since different times. Before this enum,
 * which one applied was <b>guessed from the status</b>: whoever printed asked "is it
 * in picking?" and, if not, assumed A4. A new status in the picking circuit made
 * the wrong document come out without anyone noticing.
 *
 * <p>The flow is a fact about the document, not a consequence of where it happens to be stopped. It — and
 * only it — decides three things: whether it needs approval, which document is printed, and whether it
 * enters the warehouse picking circuit.
 *
 * <p>See {@code docs/ENCOMENDA_DUAS_VIAS_SPEC.md}.
 */
public enum OrderKind {

    /**
     * Formal commercial commitment with the client. Goes through the approvals engine before being
     * invoiceable and prints on A4 with the same design as the invoice.
     */
    FORMAL_ORDER("Encomenda (A4)"),

    /**
     * Internal warehouse work: reserves stock, prints a thermal receipt and goes on to picking.
     * Does not go through approval — money and stock only move on invoicing, which has its
     * own locks (credit limit, available stock).
     */
    PICKING_REQUEST("Pedido de separação"),

    /**
     * Request from one of the company's own stores to the warehouse that supplies it. Ends in a
     * <b>transfer between warehouses</b>, not in an invoice: the goods change warehouse and remain
     * the company's.
     *
     * <p>Does not go through approval because the transfer already requires MANAGER/ADMIN to move stock —
     * asking for authorisation at both ends would be asking twice for the same act.
     *
     * <p>See {@code docs/REPOSICAO_INTERNA_SPEC.md}.
     */
    INTERNAL_REPLENISHMENT("Reposição interna");

    private final String label;

    OrderKind(String label) {
        this.label = label;
    }

    /** Rótulo em PT-MZ. O operador nunca vê o nome da constante. */
    public String label() {
        return label;
    }

    public boolean requiresApproval() {
        return this == FORMAL_ORDER;
    }

    /** 80 mm receipt (with the POS receipt design) instead of A4. */
    public boolean isThermal() {
        return this != FORMAL_ORDER;
    }

    /** Goes through awaiting picking → picking → picked. Warehouse work. */
    public boolean usesSeparationFlow() {
        return this != FORMAL_ORDER;
    }

    /**
     * Whether this flow ends in an invoice to the client.
     *
     * <p><b>It is the lock that stops stock from leaving twice.</b> An internal replenishment ends in a
     * transfer; if it could also be invoiced, the goods would leave once on approval of the
     * transfer and again on invoicing — and the second departure would come from the warehouse they had already
     * left. The lock lives here, in the document, and not in an on-screen warning.
     */
    public boolean isBillable() {
        return this != INTERNAL_REPLENISHMENT;
    }

    /** Only internal replenishment converts into a transfer between warehouses. */
    public boolean usesWarehouseTransfer() {
        return this == INTERNAL_REPLENISHMENT;
    }

    /** Internal replenishment needs to know which store it is going to. */
    public boolean requiresDestinationWarehouse() {
        return this == INTERNAL_REPLENISHMENT;
    }

    /**
     * The flow to use when the request does not declare one — {@link #FORMAL_ORDER}, which is the behaviour
     * the system has always had on the commercial side (R1 of the spec).
     */
    public static OrderKind orDefault(OrderKind kind) {
        return kind == null ? FORMAL_ORDER : kind;
    }
}
