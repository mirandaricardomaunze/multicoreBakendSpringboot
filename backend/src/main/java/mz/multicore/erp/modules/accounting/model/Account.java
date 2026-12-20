package mz.multicore.erp.modules.accounting.model;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/**
 * Account in the chart of accounts (PGC-NIRF), per company.
 *
 * <p>The chart is hierarchical by code: {@code 2} → {@code 21} → {@code 2101}. Only the leaves
 * ({@link #postable}) accept postings; parent accounts exist for summing. Posting to a
 * parent account is the classic error that makes the trial balance stop closing by class.
 */
@Entity
@Table(name = "accounts", uniqueConstraints = @UniqueConstraint(
        name = "uk_accounts_company_code", columnNames = {"company_id", "code"}))
@Getter
@Setter
public class Account extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** PGC-NIRF code, e.g. {@code "1101"}. Unique per company (numbering is per tenant, V31). */
    @Column(name = "code", nullable = false, length = 20)
    private String code;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_class", nullable = false, length = 40)
    private AccountClass accountClass;

    /**
     * Nature of the balance. <b>Stored on the account</b>, not derived from the class: Customers and
     * Suppliers are both class 2 and have opposite natures.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "nature", nullable = false, length = 10)
    private AccountNature nature;

    /** Accepts postings (leaf account). Parent accounts only aggregate. */
    @Column(name = "postable", nullable = false)
    private boolean postable = true;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    /** Code of the parent account, or {@code null} at the class root. Derived from the code itself. */
    @Column(name = "parent_code", length = 20)
    private String parentCode;

    /**
     * Code of the parent account according to the chart convention: one digit fewer.
     * {@code "2101"} → {@code "210"}; {@code "2"} → {@code null}.
     */
    public static String parentCodeOf(String code) {
        if (code == null || code.trim().length() <= 1) return null;
        return code.trim().substring(0, code.trim().length() - 1);
    }
}
