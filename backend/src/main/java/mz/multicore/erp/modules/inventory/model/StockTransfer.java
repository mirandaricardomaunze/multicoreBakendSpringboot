package mz.multicore.erp.modules.inventory.model;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.architecture.security.ApprovableDocument;
import mz.multicore.erp.modules.company.model.Company;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "stock_transfers", uniqueConstraints = @UniqueConstraint(
        name = "uk_stock_transfers_company_number", columnNames = {"company_id", "transfer_number"}))
@Getter
@Setter
public class StockTransfer extends BaseEntity implements ApprovableDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "transfer_number", nullable = false)
    private String transferNumber;

    @Column(name = "transfer_date", nullable = false)
    private LocalDateTime transferDate = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "origin_warehouse_id", nullable = false)
    private Warehouse originWarehouse;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destination_warehouse_id", nullable = false)
    private Warehouse destinationWarehouse;

    /**
     * Transfer note lifecycle. Starts as DRAFT; stock only leaves the source warehouse
     * when a MANAGER/ADMIN approves (status APPROVED). REJECTED/CANCELLED never move stock.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private TransferStatus status = TransferStatus.DRAFT;

    @Column(name = "responsible")
    private String responsible;

    @Column(name = "vehicle")
    private String vehicle;

    @Column(name = "driver_name", length = 120)
    private String driverName;

    @Column(name = "vehicle_plate", length = 30)
    private String vehiclePlate;

    @Column(name = "notes", length = 500)
    private String notes;

    /**
     * Replenishment order that originated this transfer, or that was registered from it.
     * Null for a transfer made directly. See {@code docs/REPOSICAO_INTERNA_SPEC.md}.
     */
    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "order_number", length = 40)
    private String orderNumber;

    /** Quem aprovou/rejeitou a guia (username). Null enquanto pendente. */
    @Column(name = "approved_by")
    private String approvedBy;

    /** Moment of the approval/rejection decision. Null while pending. */
    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    /** Rejection reason, when status = REJECTED. */
    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    /** Opt-in: stock only enters the destination once receipt is confirmed. */
    @Column(name = "requires_receipt", nullable = false, columnDefinition = "boolean default false")
    private boolean requiresReceipt = false;

    @Column(name = "dispatched_at")
    private LocalDateTime dispatchedAt;

    @Column(name = "dispatched_by", length = 100)
    private String dispatchedBy;

    @Column(name = "received_at")
    private LocalDateTime receivedAt;

    @Column(name = "received_by", length = 100)
    private String receivedBy;

    @Column(name = "receipt_notes", length = 500)
    private String receiptNotes;

    @Column(name = "receipt_idempotency_key", length = 60)
    private String receiptIdempotencyKey;

    @Column(name = "receipt_request_fingerprint", length = 64)
    private String receiptRequestFingerprint;

    @OneToMany(mappedBy = "transfer", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<StockTransferLine> lines = new ArrayList<>();
}
