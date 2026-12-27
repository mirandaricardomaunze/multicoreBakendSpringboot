package mz.multicore.erp.modules.comercial.model;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.architecture.security.ApprovableDocument;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Customer Delivery Guide - document that accompanies goods shipped from an
 * order. It issues stock out (SALE) only on approval. Numbering series {@code GR}, unique per
 * company. See docs/GUIA_REMESSA_ENCOMENDA_SPEC.md.
 */
@Entity
@Table(name = "delivery_guides", uniqueConstraints = @UniqueConstraint(
        name = "uk_delivery_guides_company_number", columnNames = {"company_id", "guide_number"}))
@Getter
@Setter
public class DeliveryGuide extends BaseEntity implements ApprovableDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "guide_number", nullable = false)
    private String guideNumber;

    @Column(name = "guide_date", nullable = false)
    private LocalDateTime guideDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    /** Source order; null when the guide is issued standalone. */
    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "order_number")
    private String orderNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    /** Buyer label when the order is for "Consumidor Final" (no registered customer). */
    @Column(name = "walk_in_name", length = 120)
    private String walkInName;

    /** Warehouse the goods leave from (the same as the order's). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Column(name = "total_amount", nullable = false)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    /** Invoice that bills this guide; null while the goods are still to be invoiced. */
    @Column(name = "invoice_id")
    private Long invoiceId;

    @Column(name = "invoice_number", length = 50)
    private String invoiceNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private DeliveryGuideStatus status = DeliveryGuideStatus.PENDING_APPROVAL;

    // ─── Transporte (livre; impresso na guia) ───────────────────────────────
    @Column(name = "responsible", length = 120)
    private String responsible;

    @Column(name = "vehicle", length = 120)
    private String vehicle;

    @Column(name = "notes", length = 500)
    private String notes;

    // ─── Agenda de entrega (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.1) ────────
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'UNSCHEDULED'")
    @Column(name = "delivery_status", nullable = false, length = 20)
    private DeliveryStatus deliveryStatus = DeliveryStatus.UNSCHEDULED;

    @Column(name = "scheduled_date")
    private LocalDate scheduledDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "scheduled_period", length = 20)
    private DeliveryPeriod scheduledPeriod;

    /** Fleet vehicle (id only: the fleet is another module). */
    @Column(name = "delivery_vehicle_id")
    private Long deliveryVehicleId;

    /** Vehicle licence plate at the time it was scheduled. */
    @Column(name = "delivery_vehicle_label", length = 20)
    private String deliveryVehicleLabel;

    /** Reason for the last "Não entregue" (not delivered) attempt; cleared on reschedule. */
    @Column(name = "not_delivered_reason", length = 255)
    private String notDeliveredReason;

    // ─── Decision (approval / rejection) ─────────────────────────────────────
    @Column(name = "approved_by", length = 80)
    private String approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @OneToMany(mappedBy = "guide", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DeliveryGuideLine> lines = new ArrayList<>();

    public void addLine(DeliveryGuideLine line) {
        lines.add(line);
        line.setGuide(this);
    }
}
