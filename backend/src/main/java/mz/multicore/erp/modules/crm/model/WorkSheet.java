package mz.multicore.erp.modules.crm.model;

import mz.multicore.erp.architecture.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "crm_work_sheets")
@Getter
@Setter
public class WorkSheet extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ticket_id", nullable = false)
    private SupportTicket supportTicket;

    @Column(name = "technician_name", nullable = false)
    private String technicianName;

    @Column(name = "hours_worked", nullable = false)
    private BigDecimal hoursWorked;

    @Column(name = "description", nullable = false, length = 1000)
    private String description;

    @Column(name = "parts_used", length = 500)
    private String partsUsed;

    @Column(name = "parts_cost", nullable = false)
    private BigDecimal partsCost = BigDecimal.ZERO;

    /**
     * Hourly rate applied on this sheet, stored at the time of registration. Previously the rate was a
     * constant in the code and the sheet total did not explain how it was reached; now it is printed on the
     * sheet and in the PDF, and the technician can justify it to the customer.
     */
    @Column(name = "hourly_rate", nullable = false)
    private BigDecimal hourlyRate = BigDecimal.ZERO;

    @Column(name = "total_value", nullable = false)
    private BigDecimal totalValue = BigDecimal.ZERO;

    @Column(name = "is_billed", nullable = false)
    private Boolean isBilled = false;

    /**
     * Cancelled sheet. Cancelling does not delete: a wrong sheet must stay visible with the reason,
     * otherwise the customer asks about work recorded last week and there is no trace.
     * Only sheets <b>not yet invoiced</b> can be cancelled.
     */
    @Column(name = "voided", nullable = false)
    private boolean voided = false;

    @Column(name = "void_reason", length = 500)
    private String voidReason;
}
