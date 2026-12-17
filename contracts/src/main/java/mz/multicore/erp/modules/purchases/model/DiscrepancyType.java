package mz.multicore.erp.modules.purchases.model;

/**
 * Type of discrepancy in the goods-receipt check.
 *
 * <p>They are different things and are handled differently: damaged goods <b>arrived</b>
 * (the supplier delivered and will want to be paid), missing goods <b>did not arrive</b>. Lumping them
 * together would lose the only information that is useful for making a claim.
 */
public enum DiscrepancyType {

    /** Arrived, but damaged or out of condition: does not enter stock. */
    DAMAGED("Danificada"),

    /** Did not arrive and the operator declares it will not (short close of the line). */
    MISSING("Em falta");

    private final String label;

    DiscrepancyType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
