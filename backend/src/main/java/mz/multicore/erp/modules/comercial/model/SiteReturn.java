package mz.multicore.erp.modules.comercial.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * On-site return of a delivered guide: the driver records what came back; it starts as "A caminho do armazém" and does not
 * touch stock; stock returns when management receives it at the warehouse (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3).
 */
@Entity
@Table(name = "site_returns")
@Getter
@Setter
public class SiteReturn extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "guide_id", nullable = false)
    private DeliveryGuide guide;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SiteReturnStatus status = SiteReturnStatus.PENDING_RECEIPT;

    @Column(name = "reason", nullable = false, length = 255)
    private String reason;

    @Column(name = "registered_at", nullable = false)
    private LocalDateTime registeredAt;

    @Column(name = "registered_by", length = 80)
    private String registeredBy;

    @Column(name = "received_at")
    private LocalDateTime receivedAt;

    @Column(name = "received_by", length = 80)
    private String receivedBy;

    @Column(name = "cancel_reason", length = 255)
    private String cancelReason;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancelled_by", length = 80)
    private String cancelledBy;

    /** Credit note proposed at reception, when the guide had already been invoiced (§3.3). */
    @Column(name = "credit_note_id")
    private Long creditNoteId;

    @Column(name = "credit_note_number", length = 255)
    private String creditNoteNumber;

    /** Why the credit note could not be created: management handles it by hand (bell notice, §3.3). */
    @Column(name = "credit_note_issue", length = 500)
    private String creditNoteIssue;

    @OneToMany(mappedBy = "siteReturn", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SiteReturnLine> lines = new ArrayList<>();

    public void addLine(SiteReturnLine line) {
        line.setSiteReturn(this);
        lines.add(line);
    }
}
