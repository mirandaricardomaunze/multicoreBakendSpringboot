package mz.multicore.erp.modules.comercial.model;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.ApprovableDocument;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

import mz.multicore.erp.modules.comercial.service.OrderReservationWatcher;
import mz.multicore.erp.modules.comercial.service.OrderStatusChangePublisher;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.inventory.model.Warehouse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Entity
@Table(name = "customer_orders", uniqueConstraints = @UniqueConstraint(
        name = "uk_customer_orders_company_number", columnNames = {"company_id", "order_number"}))
@EntityListeners({OrderStatusChangePublisher.class, OrderReservationWatcher.class})
@Getter
@Setter
public class Order extends BaseEntity implements ApprovableDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_number")
    private String orderNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    /** Free-text buyer name when the order is for "Consumidor Final" - does not create a customer
     *  record, it only serves as a label on the receipt / lookups. Null for registered customers. */
    @Column(name = "walk_in_name", length = 120)
    private String walkInName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id")
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warehouse_id")
    private Warehouse warehouse;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "business_unit_id")
    private mz.multicore.erp.modules.purchases.model.BusinessUnit businessUnit;

    @Column(name = "total_before_tax", nullable = false)
    private BigDecimal totalBeforeTax = BigDecimal.ZERO;

    @Column(name = "tax_amount", nullable = false)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "status", nullable = false)
    /** Name of an {@link OrderStatus}; text in the database, always compared through the enum. */
    private String status = OrderStatus.PENDING.name();

    /**
     * Status as stored in the database (read or just saved) - used only to know, at the end of the flush, whether the
     * status actually changed and to notify via {@code OrderStatusChangedEvent} (WH-02). Not a column.
     */
    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private String persistedStatus;

    /**
     * Order channel - decides approval, document format and whether it enters picking.
     * Declared at creation and immutable thereafter (R6). See {@link OrderKind}.
     */
    /**
     * Width 40 and not 20: {@code INTERNAL_REPLENISHMENT} has 22 characters and did not fit in the column
     * created by V43, so the new channel blew up on save. Deliberate headroom so the next channel
     * does not repeat the problem. See V46.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 40)
    private OrderKind kind = OrderKind.FORMAL_ORDER;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderLine> lines = new ArrayList<>();

    @Column(name = "invoice_id")
    private Long invoiceId;

    // ─── Origem e condições acordadas (ver docs/ENCOMENDA_PROFISSIONAL_SPEC.md) ──
    /** Quotation that originated this order. Null = order created without a prior agreement. */
    @Column(name = "quotation_id")
    private Long quotationId;

    @Column(name = "quotation_number")
    private String quotationNumber;

    /** Terms copied from the quotation at conversion - never read by reference: a commitment
     *  already made does not change because the source document changed. */
    @Column(name = "payment_terms", length = 200)
    private String paymentTerms;

    @Column(name = "delivery_terms", length = 200)
    private String deliveryTerms;

    @Column(name = "notes", length = 1000)
    private String notes;

    /** Date promised to the customer, calculated at confirmation and <b>stored</b> (same mould as
     *  {@code Invoice.dueDate}): changing the agreed term tomorrow does not alter what was already promised. */
    @Column(name = "expected_delivery_date")
    private LocalDate expectedDeliveryDate;

    /** Delivery guide generated from this order (null while there is no active guide).
     *  Separate path from invoicing: an order becomes a guide OR an invoice, never both. */
    @Column(name = "delivery_guide_id")
    private Long deliveryGuideId;

    // ─── Reposição interna (ver docs/REPOSICAO_INTERNA_SPEC.md) ──────────────
    /**
     * Receiving warehouse - the store that requested. Required for internal replenishment, null for everything else.
     *
     * <p>The {@link #warehouse} remains the origin. Storing the destination on the request is what guarantees
     * the goods reach whoever asked for them: without it, the conversion would have to ask again.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destination_warehouse_id")
    private Warehouse destinationWarehouse;

    /** Transferência gerada a partir desta encomenda (null enquanto não houver). */
    @Column(name = "stock_transfer_id")
    private Long stockTransferId;

    @Column(name = "transfer_number", length = 40)
    private String transferNumber;

    /** Timestamp of the last print of the order (null if never printed). */
    @Column(name = "printed_at")
    private LocalDateTime printedAt;

    /** How many times the order has been printed. Used by the UI to warn about reprints. */
    @Column(name = "print_count", nullable = false)
    private int printCount = 0;

    /** Username of the operator who made the last print. */
    @Column(name = "last_printed_by", length = 80)
    private String lastPrintedBy;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Column(name = "reservation_active", nullable = false)
    private boolean reservationActive;

    // ─── Origem externa (docs/API_PUBLICA_WEBHOOKS_SPEC.md §3.4) ──────────────
    /** Where the order came in from; desktop ones are {@link OrderOrigin#DESKTOP}. */
    @Enumerated(EnumType.STRING)
    @Column(name = "origin", nullable = false, length = 20,
            columnDefinition = "varchar(20) default 'DESKTOP' not null")
    private OrderOrigin origin = OrderOrigin.DESKTOP;

    /** Name of the API key that created it (e.g. "Loja online"); null for desktop ones. */
    @Column(name = "origin_name", length = 120)
    private String originName;

    /** Reference in the external system (order number in the online store); null for desktop ones. */
    @Column(name = "external_reference", length = 80)
    private String externalReference;

    /** Contact phone of the Consumidor Final who ordered through an external system. */
    @Column(name = "contact_phone", length = 40)
    private String contactPhone;

    /** Online store (docs/LOJA_ONLINE_SPEC.md §3.5): "Levantamento — {loja}" or "Entrega — {zona}"; null for the others. */
    @Column(name = "fulfilment_label", length = 120)
    private String fulfilmentLabel;

    /** Online store checkout address, only for home delivery. */
    @Column(name = "delivery_address", length = 255)
    private String deliveryAddress;

    /** SHA-256 of the body that created the order via the API (§3.4.2): identical repeat -> 200, different -> 409. */
    @Column(name = "request_fingerprint", length = 64)
    private String requestFingerprint;

    @Version
    private long version;

    /** Releases the stock the order had promised; nothing changes if there is no active reservation. */
    public void releaseReservation() {
        if (!reservationActive) {
            return;
        }
        reservationActive = false;
        lines.forEach(line -> line.setReservedQuantity(BigDecimal.ZERO));
    }

    public void addLine(OrderLine line) {
        lines.add(line);
        line.setOrder(this);
    }

    /**
     * Calculates and stores the promised delivery date. Pure domain rule, no IO - same mould as
     * {@code Invoice.assignDueDate}.
     *
     * @param confirmedOn confirmation date (the term counts from here, not from internal approval)
     * @param days        agreed days; <b>null leaves the date undefined</b>, which is the case for
     *                    orders that promised none (the behaviour of the whole base prior to V45)
     */
    public void assignExpectedDelivery(LocalDate confirmedOn, Integer days) {
        if (days == null) {
            this.expectedDeliveryDate = null;
            return;
        }
        if (confirmedOn == null) {
            throw new BusinessRuleException("Data de confirmação obrigatória para calcular a entrega.");
        }
        if (days <= 0) {
            throw new BusinessRuleException("O prazo de entrega deve ser de pelo menos um dia.");
        }
        this.expectedDeliveryDate = confirmedOn.plusDays(days);
    }

    /**
     * The promised date has passed and the order has not yet been delivered or closed. What is already
     * invoiced, shipped by guide or cancelled is not late - it is done.
     */
    public boolean isDeliveryOverdue(LocalDate today) {
        if (today == null || expectedDeliveryDate == null || !today.isAfter(expectedDeliveryDate)) {
            return false;
        }
        return !OrderStatus.isClosed(status);
    }

    /**
     * Previous status when the stored status has changed since the last read/save, and it starts remembering the current one;
     * empty when it did not change or when the order was just created (creating is not a status change).
     */
    public Optional<String> takePersistedStatusChange() {
        String previous = persistedStatus;
        persistedStatus = status;
        if (previous == null || previous.equals(status)) {
            return Optional.empty();
        }
        return Optional.of(previous);
    }

    /** Remembers the status as it was stored (after reading or creating the order). */
    public void rememberPersistedStatus() {
        persistedStatus = status;
    }
}
