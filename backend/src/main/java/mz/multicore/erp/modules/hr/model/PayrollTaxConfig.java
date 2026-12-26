package mz.multicore.erp.modules.hr.model;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "payroll_tax_configs")
@Getter
@Setter
public class PayrollTaxConfig extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "employee_inss_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal employeeInssRate;

    @Column(name = "employer_inss_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal employerInssRate;

    @Column(name = "legal_basis", length = 500)
    private String legalBasis;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    /*
     * IRPS withholding table (art. 65-A): the tax goes down by a fixed amount for the employee's dependents, the
     * same in every band, and not in proportion to their number (50 / 75 / 100 / 150 MT for 1 / 2 / 3 / 4 or more).
     */
    @Column(name = "dependent_reduction_1", nullable = false, precision = 14, scale = 2)
    private BigDecimal dependentReduction1 = BigDecimal.ZERO;

    @Column(name = "dependent_reduction_2", nullable = false, precision = 14, scale = 2)
    private BigDecimal dependentReduction2 = BigDecimal.ZERO;

    @Column(name = "dependent_reduction_3", nullable = false, precision = 14, scale = 2)
    private BigDecimal dependentReduction3 = BigDecimal.ZERO;

    @Column(name = "dependent_reduction_4", nullable = false, precision = 14, scale = 2)
    private BigDecimal dependentReduction4 = BigDecimal.ZERO;

    @OneToMany(mappedBy = "config", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lowerBound ASC")
    private List<PayrollIrpsBracket> brackets = new ArrayList<>();

    /** Reduction of the withheld tax for this number of dependents (4 or more share the last column). */
    public BigDecimal dependentReduction(int dependents) {
        BigDecimal value = switch (Math.min(Math.max(dependents, 0), 4)) {
            case 1 -> dependentReduction1;
            case 2 -> dependentReduction2;
            case 3 -> dependentReduction3;
            case 4 -> dependentReduction4;
            default -> BigDecimal.ZERO;
        };
        return value == null ? BigDecimal.ZERO : value;
    }

    public void setDependentReductions(List<BigDecimal> reductions) {
        List<BigDecimal> values = reductions == null ? List.of() : reductions;
        dependentReduction1 = values.size() > 0 && values.get(0) != null ? values.get(0) : BigDecimal.ZERO;
        dependentReduction2 = values.size() > 1 && values.get(1) != null ? values.get(1) : BigDecimal.ZERO;
        dependentReduction3 = values.size() > 2 && values.get(2) != null ? values.get(2) : BigDecimal.ZERO;
        dependentReduction4 = values.size() > 3 && values.get(3) != null ? values.get(3) : BigDecimal.ZERO;
    }

    public List<BigDecimal> getDependentReductions() {
        return List.of(dependentReduction(1), dependentReduction(2), dependentReduction(3), dependentReduction(4));
    }
}
