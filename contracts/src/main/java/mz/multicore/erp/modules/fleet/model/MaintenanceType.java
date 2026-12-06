package mz.multicore.erp.modules.fleet.model;

/** Kind of work done on a vehicle. Only a {@link #SERVICE} restarts the count to the next planned service. */
public enum MaintenanceType {
    SERVICE("Revisão"),
    REPAIR("Reparação"),
    TYRES("Pneus"),
    OTHER("Outro");

    private final String label;

    MaintenanceType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
