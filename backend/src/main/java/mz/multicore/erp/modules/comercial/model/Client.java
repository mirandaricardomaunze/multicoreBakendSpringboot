package mz.multicore.erp.modules.comercial.model;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "clients")
@Getter
@Setter
public class Client extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "tax_id", nullable = false, unique = true)
    private String taxId; // NIF in Portugal / CNPJ/CPF in Brazil

    /** Opcional desde a V137 (IMPORTACAO_DADOS_SPEC §4.1). */
    @Column(name = "email")
    private String email;

    @Column(name = "address")
    private String address;

    /**
     * Agreed payment term, in days. Zero (the default) means payment on the spot - the
     * behaviour of the whole base prior to V35, so nothing changes for anyone who does not set it.
     */
    @Column(name = "payment_terms_days", nullable = false)
    private Integer paymentTermsDays = 0;

    /**
     * Ceiling on outstanding debt. <b>Null = no limit</b> (free credit, the behaviour of
     * the whole base prior to V36). Zero is different from null: it means "no credit sales".
     */
    @Column(name = "credit_limit", precision = 14, scale = 2)
    private BigDecimal creditLimit;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "client_companies",
            joinColumns = @JoinColumn(name = "client_id"),
            inverseJoinColumns = @JoinColumn(name = "company_id"),
            uniqueConstraints = @UniqueConstraint(name = "uk_client_company", columnNames = {"client_id", "company_id"})
    )
    private Set<Company> companies = new LinkedHashSet<>();

    public boolean belongsToCompany(Long companyId) {
        return companyId != null && companies.stream().anyMatch(company -> companyId.equals(company.getId()));
    }

    /** Prazo de pagamento em dias, nunca nulo nem negativo (mesmo padrão de {@code effectiveTaxRate}). */
    public int effectivePaymentTermsDays() {
        return paymentTermsDays == null || paymentTermsDays < 0 ? 0 : paymentTermsDays;
    }

    /** Has a debt ceiling defined. Without a ceiling, credit is free - which is not the same as a zero ceiling. */
    public boolean hasCreditLimit() {
        return creditLimit != null;
    }

    /**
     * How much more can be sold on credit, given the current debt. {@code null} when no limit
     * is defined (free credit). Never negative: a customer who has already exceeded the limit has zero available.
     */
    public BigDecimal creditAvailable(BigDecimal currentDebt) {
        if (!hasCreditLimit()) return null;
        BigDecimal debt = currentDebt == null ? BigDecimal.ZERO : currentDebt;
        BigDecimal available = creditLimit.subtract(debt);
        return available.signum() >= 0 ? available : BigDecimal.ZERO;
    }

    /**
     * <b>Single source</b> of the decision "does this credit sale fit within the limit?".
     *
     * @param currentDebt customer's debt already outstanding
     * @param newDebt     amount this sale will add to the debt
     */
    public boolean exceedsCreditLimit(BigDecimal currentDebt, BigDecimal newDebt) {
        if (!hasCreditLimit()) return false;
        BigDecimal debt = currentDebt == null ? BigDecimal.ZERO : currentDebt;
        BigDecimal addition = newDebt == null ? BigDecimal.ZERO : newDebt;
        if (addition.signum() <= 0) return false; // a sale paid on the spot does not consume credit
        return debt.add(addition).compareTo(creditLimit) > 0;
    }
}
