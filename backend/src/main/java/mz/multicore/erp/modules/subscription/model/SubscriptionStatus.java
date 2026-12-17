package mz.multicore.erp.modules.subscription.model;

/** Subscription status. EXPIRED is derived (validity in the past); the others are explicit. */
public enum SubscriptionStatus {
    TRIAL("Avaliação"),
    ACTIVE("Activa"),
    SUSPENDED("Suspensa"),
    EXPIRED("Expirada");

    private final String label;

    SubscriptionStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Statuses that allow the company's users to log in. */
    public boolean allowsLogin() {
        return this == ACTIVE || this == TRIAL;
    }
}
