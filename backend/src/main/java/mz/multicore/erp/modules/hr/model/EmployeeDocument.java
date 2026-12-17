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

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * An employee document with an expiry date. See docs/RH_COMPLETO_SPEC.md §B8.8.
 *
 * <p><b>A foreign worker's DIRE expiring without warning means a fine</b>, and there was no place
 * in the system where that date existed.
 *
 * <p>Expiry is <b>derived</b> from the date against today, never stored: same lesson as the quotation, the
 * contract and the withholding. No nightly scheduler and no stale rows between runs.
 */
@Entity
@Table(name = "employee_documents")
@Getter
@Setter
public class EmployeeDocument extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    /** BI · DIRE · PASSAPORTE · NUIT · CERTIFICADO · OUTRO. Text, not an enum: each country has its own. */
    @Column(name = "document_type", nullable = false, length = 40)
    private String documentType;

    @Column(name = "document_number", length = 80)
    private String documentNumber;

    @Column(name = "issue_date")
    private LocalDate issueDate;

    /**
     * Null = <b>does not expire</b> (NUIT, lifetime BI). Not the same as "not filled in yet", and so
     * the alert only looks at those with a date; warning about a document with no expiry would be
     * noise that teaches people to ignore the bell.
     */
    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "notes", length = 500)
    private String notes;

    public boolean isExpired(LocalDate today) {
        return expiryDate != null && today != null && today.isAfter(expiryDate);
    }

    /** Days until expiry; null when the document does not expire. */
    public Long daysUntilExpiry(LocalDate today) {
        if (expiryDate == null || today == null) {
            return null;
        }
        return ChronoUnit.DAYS.between(today, expiryDate);
    }
}
