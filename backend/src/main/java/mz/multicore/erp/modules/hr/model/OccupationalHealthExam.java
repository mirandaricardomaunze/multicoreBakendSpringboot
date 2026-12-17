package mz.multicore.erp.modules.hr.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.purchases.model.Supplier;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Occupational health exam, immutable over time; a renewal creates a new row. */
@Entity
@Table(name = "occupational_health_exams")
@Getter
@Setter
public class OccupationalHealthExam extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Column(name = "card_number", length = 80)
    private String cardNumber;

    @Column(name = "exam_date", nullable = false)
    private LocalDate examDate;

    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate;

    /** FIT · FIT_WITH_RESTRICTIONS · UNFIT. */
    @Column(name = "fitness_result", nullable = false, length = 30)
    private String fitnessResult;

    /**
     * The provider that performed the exam, in the supplier registry, which is where the clinic's invoice lives.
     * Nullable: clinics not yet registered and records prior to V59 only have {@link #clinic}.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "provider_id")
    private Supplier provider;

    /** Clinic name as free text, for when there is no registered provider. */
    @Column(name = "clinic", length = 160)
    private String clinic;

    @Column(name = "doctor_name", length = 160)
    private String doctorName;

    @Column(name = "restrictions", length = 1000)
    private String restrictions;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "attachment_name", length = 255)
    private String attachmentName;

    @Column(name = "attachment_data", length = 16_777_216)
    private byte[] attachmentData;

    /** Cost of the exam, borne by the employer. Nullable: not everyone records the invoice. */
    @Column(name = "cost", precision = 19, scale = 2)
    private BigDecimal cost;

    @Column(name = "invoice_number", length = 60)
    private String invoiceNumber;

    /** Data em que a clínica foi paga. Nulo = por pagar. */
    @Column(name = "paid_at")
    private LocalDate paidAt;

    public long daysUntilExpiry(LocalDate today) {
        return ChronoUnit.DAYS.between(today, expiryDate);
    }

    /** An exam with no cost recorded is not "unpaid"; it is not yet invoiced. */
    public boolean isPayable() {
        return cost != null && cost.signum() > 0;
    }

    public boolean isPaid() {
        return paidAt != null;
    }

    /** The name to display: the registered provider takes precedence over the free text. */
    public String providerLabel() {
        return provider != null ? provider.getName() : clinic;
    }
}
