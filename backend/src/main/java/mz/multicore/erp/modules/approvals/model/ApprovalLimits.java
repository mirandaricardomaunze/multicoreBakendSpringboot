package mz.multicore.erp.modules.approvals.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;

import java.math.BigDecimal;

/** The approvals engine's limits a company chose (V192); without a row the base limits apply. */
@Entity
@Table(name = "approval_limits")
@Getter
@Setter
public class ApprovalLimits extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false, unique = true)
    private Long companyId;

    @Column(name = "auto_approve_limit", nullable = false, precision = 19, scale = 2)
    private BigDecimal autoApproveLimit;

    @Column(name = "manager_limit", nullable = false, precision = 19, scale = 2)
    private BigDecimal managerLimit;

    @Column(name = "updated_by")
    private String updatedBy;
}
