package mz.multicore.erp.modules.fiscal.model;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Configurable tax rate (IVA, Withholding, IRPC, ICE).
 * The value is stored as a fraction — for example 0.16 for 16%, 0.05 for 5%.
 */
@Entity
@Table(name = "tax_rates", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"code"})
})
@Getter
@Setter
public class TaxRate extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, length = 30)
    private String code;     // Ex: "IVA16", "IVA5", "RF_SERV", "IRPC32"

    @Column(name = "name", nullable = false)
    private String name;     // Ex: "IVA Normal (16%)"

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 30)
    private TaxType type;

    @Column(name = "rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal rate;   // 0.0000 – 9.9999  (16% -> 0.1600)

    @Column(name = "legal_basis", length = 300)
    private String legalBasis; // ex: "DL 8/2024, art. 9"

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "tax_rate_companies",
            joinColumns = @JoinColumn(name = "tax_rate_id"),
            inverseJoinColumns = @JoinColumn(name = "company_id"),
            uniqueConstraints = @UniqueConstraint(name = "uk_tax_rate_company", columnNames = {"tax_rate_id", "company_id"})
    )
    private Set<Company> companies = new LinkedHashSet<>();
}
