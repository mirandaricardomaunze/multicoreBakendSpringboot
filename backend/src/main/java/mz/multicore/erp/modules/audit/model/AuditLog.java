package mz.multicore.erp.modules.audit.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Immutable once written: Hibernate never issues an UPDATE for it (the repository offers no delete). */
@Entity
@org.hibernate.annotations.Immutable
@Table(name = "audit_logs")
@Getter
@Setter
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_time", nullable = false)
    private LocalDateTime eventTime = LocalDateTime.now();

    @Column(name = "username", nullable = false)
    private String username;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "action", nullable = false)
    private String action; // LOGIN, LOGOUT, DOC_CANCEL, BACKUP, stock_adjust, POS_SESSION

    @Column(name = "details", length = 1000)
    private String details;

    @Column(name = "ip_address", length = 50)
    private String ipAddress;
}
