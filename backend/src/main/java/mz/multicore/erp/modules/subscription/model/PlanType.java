package mz.multicore.erp.modules.subscription.model;

/** A company's subscription plan on the platform. */
public enum PlanType {
    TRIAL("Avaliação"),
    BASIC("Básico"),
    PRO("Profissional"),
    ENTERPRISE("Empresarial");

    private final String label;

    PlanType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
