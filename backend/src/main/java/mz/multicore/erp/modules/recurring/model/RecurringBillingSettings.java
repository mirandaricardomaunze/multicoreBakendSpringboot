package mz.multicore.erp.modules.recurring.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;

import java.time.LocalDateTime;

/** Per company: whether due contracts are billed automatically every morning, and how the last run went (V183). */
@Entity
@Table(name = "recurring_billing_settings")
@Getter
@Setter
public class RecurringBillingSettings extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false, unique = true)
    private Long companyId;

    @Column(name = "auto_billing_enabled", nullable = false)
    private boolean autoBillingEnabled;

    @Column(name = "last_run_at")
    private LocalDateTime lastRunAt;

    @Column(name = "last_run_summary", length = 500)
    private String lastRunSummary;
}
