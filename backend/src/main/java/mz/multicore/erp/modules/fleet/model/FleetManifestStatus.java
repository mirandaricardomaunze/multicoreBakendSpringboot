package mz.multicore.erp.modules.fleet.model;

import mz.multicore.erp.architecture.exception.BusinessRuleException;

import java.util.Locale;

/** States of a load manifest. A route is created in transit and is completed once; completed is final. */
public enum FleetManifestStatus {
    IN_TRANSIT,
    COMPLETED;

    public static FleetManifestStatus parse(String value) {
        try {
            return valueOf(value == null ? "" : value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessRuleException("Estado de manifesto inválido: " + value + ". Use IN_TRANSIT ou COMPLETED.");
        }
    }

    /** The only valid change is completing a route in transit. */
    public void requireCanMoveTo(FleetManifestStatus target) {
        if (this != IN_TRANSIT || target != COMPLETED) {
            throw new BusinessRuleException("O manifesto está " + (this == COMPLETED ? "concluído" : name())
                    + " e não pode passar a " + target.name() + ".");
        }
    }
}
