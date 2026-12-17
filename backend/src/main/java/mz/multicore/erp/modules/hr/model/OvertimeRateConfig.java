package mz.multicore.erp.modules.hr.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Overtime surcharges per tier. Modelled on {@code PayrollTaxConfig}: configurable per company,
 * with validity dates and a <b>recorded legal basis</b>. See docs/RH_COMPLETO_SPEC.md §B2 and §6.
 *
 * <p><b>There are no default values.</b> Without configuration, the system refuses to value overtime
 * hours and says why, instead of multiplying by an invented number. A surcharge written at random
 * is the worst possible outcome: it looks right and pays wrongly, and nobody notices until someone
 * complains. The values to use must be confirmed with the company's accountant.
 */
@Entity
@Table(name = "overtime_rate_configs")
@Getter
@Setter
public class OvertimeRateConfig extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    /** Multiplier on the normal hourly rate, for overtime on a working day within daytime hours. */
    @Column(name = "day_multiplier", nullable = false, precision = 7, scale = 4)
    private BigDecimal dayMultiplier;

    /** Multiplier for overtime worked within the night window. */
    @Column(name = "night_multiplier", nullable = false, precision = 7, scale = 4)
    private BigDecimal nightMultiplier;

    /** Multiplier for hours worked on a rest day or holiday. */
    @Column(name = "rest_day_multiplier", nullable = false, precision = 7, scale = 4)
    private BigDecimal restDayMultiplier;

    /**
     * Where these values came from. It lets an auditor, or the next accountant,
     * know what to check against, instead of finding three numbers with no provenance.
     */
    @Column(name = "legal_basis", length = 500)
    private String legalBasis;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    /** This configuration is in force on the given date. */
    public boolean coversDate(LocalDate date) {
        return active
                && date != null
                && !date.isBefore(effectiveFrom)
                && (effectiveTo == null || !date.isAfter(effectiveTo));
    }

    /** Multiplier of the tier. Single source: neither the service nor the dashboard picks the field by hand. */
    public BigDecimal multiplierFor(OvertimeTier tier) {
        return switch (tier) {
            case DIURNA -> dayMultiplier;
            case NOCTURNA -> nightMultiplier;
            case DESCANSO -> restDayMultiplier;
        };
    }
}
