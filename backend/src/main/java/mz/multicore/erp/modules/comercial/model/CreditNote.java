package mz.multicore.erp.modules.comercial.model;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.architecture.security.ApprovableDocument;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "credit_notes", uniqueConstraints = @UniqueConstraint(
        name = "uk_credit_notes_company_number", columnNames = {"company_id", "note_number"}))
@Getter
@Setter
public class CreditNote extends BaseEntity implements ApprovableDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "note_number", nullable = false)
    private String noteNumber;

    @Column(name = "issue_date", nullable = false)
    private LocalDateTime issueDate = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    /** Mandatory when reason is RETURN — where the stock comes back to. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warehouse_id")
    private Warehouse warehouse;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false, length = 20)
    private CreditNoteReason reason;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private NoteStatus status = NoteStatus.DRAFT;

    @Column(name = "total_before_tax", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalBeforeTax = BigDecimal.ZERO;

    @Column(name = "tax_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "approved_by")
    private String approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "pos_return_idempotency_key", length = 60)
    private String posReturnIdempotencyKey;

    @Column(name = "pos_return_request_fingerprint", length = 64)
    private String posReturnRequestFingerprint;

    /**
     * Note proposed by the reception of an on-site return: the stock already came back at reception, so approving it does not
     * touch the stock again (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3).
     */
    @Column(name = "stock_already_returned", nullable = false, columnDefinition = "boolean default false not null")
    private boolean stockAlreadyReturned;

    @OneToMany(mappedBy = "creditNote", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CreditNoteLine> lines = new ArrayList<>();

    public void addLine(CreditNoteLine line) {
        lines.add(line);
        line.setCreditNote(this);
    }
}
