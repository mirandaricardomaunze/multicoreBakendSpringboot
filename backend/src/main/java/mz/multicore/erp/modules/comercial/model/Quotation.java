package mz.multicore.erp.modules.comercial.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.inventory.model.Warehouse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Customer quotation - the price proposal that precedes the order. Numbering series {@code CT},
 * unique per company. It moves no stock, debt, cash or accounting: the commitment arises at
 * conversion into an order. See docs/COTACAO_SPEC.md.
 */
@Entity
@Table(name = "quotations", uniqueConstraints = @UniqueConstraint(
        name = "uk_quotations_company_number", columnNames = {"company_id", "quotation_number"}))
@Getter
@Setter
public class Quotation extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "quotation_number", nullable = false)
    private String quotationNumber;

    @Column(name = "quotation_date", nullable = false)
    private LocalDateTime quotationDate;

    /**
     * Last day on which the proposed price is honoured. <b>Stored on the document</b>: changing the system
     * default does not alter proposals already issued - the same lesson as {@code Invoice.dueDate} (V35).
     */
    @Column(name = "valid_until", nullable = false)
    private LocalDate validUntil;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    /** Free-text buyer label when the quotation is for "Consumidor Final" (no registered customer). */
    @Column(name = "walk_in_name", length = 120)
    private String walkInName;

    /**
     * Warehouse the goods will leave from if the proposal is accepted. It exists because conversion into an
     * order needs it - it is internal information and therefore <b>does not appear on the customer's PDF</b>.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Column(name = "total_before_tax", nullable = false)
    private BigDecimal totalBeforeTax = BigDecimal.ZERO;

    @Column(name = "tax_amount", nullable = false)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private QuotationStatus status = QuotationStatus.DRAFT;

    // ─── Commercial terms (free text; printed when filled in) ─────────
    @Column(name = "payment_terms", length = 200)
    private String paymentTerms;

    @Column(name = "delivery_terms", length = 200)
    private String deliveryTerms;

    /**
     * Delivery term in <b>days counted from confirmation</b>. It is not a date because the quotation does not
     * know when the customer will confirm - the date is born at conversion
     * ({@code Order.assignExpectedDelivery}). Null = no promised term.
     *
     * <p>Coexists with {@link #deliveryTerms} without being redundant: not every delivery promise is a
     * number ("entrega faseada", "levantamento no armazém"). The days are what the system calculates; the
     * text is what the customer read.
     */
    @Column(name = "delivery_days")
    private Integer deliveryDays;

    @Column(name = "notes", length = 1000)
    private String notes;

    // ─── Rasto da proposta ──────────────────────────────────────────────────
    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "decided_by", length = 80)
    private String decidedBy;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    /** Order generated at conversion. Filled in = this proposal has already been converted (terminal). */
    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "order_number")
    private String orderNumber;

    /** Invoice generated on direct conversion or at the POS. */
    @Column(name = "invoice_id")
    private Long invoiceId;

    @Column(name = "invoice_number")
    private String invoiceNumber;

    @OneToMany(mappedBy = "quotation", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<QuotationLine> lines = new ArrayList<>();

    @Version
    private long version;

    public void addLine(QuotationLine line) {
        lines.add(line);
        line.setQuotation(this);
    }

    /**
     * Calculates and stores the validity from the issue date. Pure domain rule, no IO -
     * same mould as {@code Invoice.assignDueDate}.
     *
     * @param issueDate    issue date
     * @param requestedDays requested validity days; null applies {@link QuotationValidity#DEFAULT_DAYS}
     */
    public void assignValidity(LocalDate issueDate, Integer requestedDays) {
        if (issueDate == null) {
            throw new BusinessRuleException("Data de emissão obrigatória para calcular a validade.");
        }
        int days = requestedDays == null ? QuotationValidity.DEFAULT_DAYS : requestedDays;
        if (days <= 0) {
            throw new BusinessRuleException("A validade da cotação deve ser de pelo menos um dia.");
        }
        this.validUntil = issueDate.plusDays(days);
    }

    /**
     * <b>Single source</b> of the question "is this price still to be honoured?". The last day of validity
     * still counts as valid - whoever receives a proposal "valid until 30/09" expects to be able to accept it
     * on the 30th.
     */
    public boolean isExpired(LocalDate today) {
        return today != null && validUntil != null && today.isAfter(validUntil);
    }

    /** Days left until it expires; zero on the last day, negative afterwards. */
    public long daysUntilExpiry(LocalDate today) {
        if (today == null || validUntil == null) return 0;
        return ChronoUnit.DAYS.between(today, validUntil);
    }

    /**
     * The proposal is alive and within its term - the two conditions conversion requires.
     * Being converted, declined, cancelled or expired returns {@code false}.
     */
    public boolean isConvertible(LocalDate today) {
        return status.isOpen() && !isExpired(today);
    }

    /**
     * What this proposal promised, so the order generated at conversion inherits it. The quotation is what
     * knows what was agreed - hence it states it, instead of the service reassembling the fields by hand.
     */
    public OrderTerms agreedTerms() {
        return new OrderTerms(id, quotationNumber, paymentTerms, deliveryTerms, deliveryDays, notes);
    }

    /** Buyer label: the free-text name when there is no registered customer. */
    public String clientLabel() {
        if (walkInName != null && !walkInName.isBlank()) {
            return walkInName;
        }
        return client != null ? client.getName() : "";
    }
}
