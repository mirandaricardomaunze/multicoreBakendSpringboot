package mz.multicore.erp.modules.comercial.model;

import mz.multicore.erp.architecture.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.inventory.model.Warehouse;

import mz.multicore.erp.architecture.exception.BusinessRuleException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "invoices", uniqueConstraints = {
        @UniqueConstraint(name = "uk_invoices_company_number", columnNames = {"company_id", "invoice_number"}),
        @UniqueConstraint(name = "uk_invoices_company_client_original",
                columnNames = {"company_id", "client_id", "original_number"})})
@Getter
@Setter
public class Invoice extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invoice_number")
    private String invoiceNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    /** Buyer name to show on the receipt. For walk-in counter sales it stores the name
     *  typed by the operator; when null, the receipt uses the registered customer's name. */
    @Column(name = "customer_name", length = 120)
    private String customerName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id")
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warehouse_id")
    private Warehouse warehouse;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "business_unit_id")
    private mz.multicore.erp.modules.purchases.model.BusinessUnit businessUnit;

    @Column(name = "cancellation_reason")
    private String cancellationReason;

    @Column(name = "total_before_tax", nullable = false)
    private BigDecimal totalBeforeTax = BigDecimal.ZERO;

    @Column(name = "tax_amount", nullable = false)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "amount_paid", nullable = false, precision = 14, scale = 2)
    private BigDecimal amountPaid = BigDecimal.ZERO;

    /** Guide that shipped the goods. With it, stock has already left and the invoice does not move it again. */
    @Column(name = "delivery_guide_id")
    private Long deliveryGuideId;

    /** Money already given back on returns (cash, card, transfer, mobile or store voucher). */
    @Column(name = "refunded_amount", nullable = false, precision = 14, scale = 2,
            columnDefinition = "numeric(14,2) default 0 not null")
    private BigDecimal refundedAmount = BigDecimal.ZERO;

    /** Efeito acumulado das notas aprovadas: débitos somam, créditos subtraem. */
    @Column(name = "note_adjustment", nullable = false, precision = 14, scale = 2,
            columnDefinition = "numeric(14,2) default 0 not null")
    private BigDecimal noteAdjustment = BigDecimal.ZERO;

    /**
     * Payment due date. Without it there is no way to know what is <b>overdue</b> - only what is
     * outstanding. Null on documents prior to V35: {@link #effectiveDueDate()} handles that.
     */
    @Column(name = "due_date")
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private InvoiceStatus status = InvoiceStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "sales_channel", nullable = false)
    private SalesChannel salesChannel = SalesChannel.MANUAL;

    /** Sale or imported "Saldo Inicial" (opening balance) (IMPORTACAO_DADOS_SPEC §5.2). */
    @Enumerated(EnumType.STRING)
    @Column(name = "document_kind", nullable = false, length = 20,
            columnDefinition = "varchar(20) default 'SALE' not null")
    private InvoiceDocumentKind documentKind = InvoiceDocumentKind.SALE;

    /** Invoice number in the old system; only on the Saldo Inicial, where together with the customer it forms the import key. */
    @Column(name = "original_number", length = 60)
    private String originalNumber;

    /**
     * Document date when it is not the registration date: on the Saldo Inicial it is the date of the old invoice. Null on sales, which
     * are dated by issuance ({@link #issueDate()}).
     */
    @Column(name = "document_date")
    private LocalDate documentDate;

    /** Free-text description of the Saldo Inicial, taken from the imported file. */
    @Column(name = "description", length = 300)
    private String description;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<InvoiceLine> lines = new ArrayList<>();

    @Column(name = "rejection_reason")
    private String rejectionReason;

    /** Referência única de contingência (ex.: CONT-20260917-192000-A1B2) gravada quando emitida offline. */
    @Column(name = "contingency_reference", length = 60)
    private String contingencyReference;

    /** SHA-256 of the POS request associated with the idempotency key. Prevents reusing the same key
     * with different lines, payments or context. */
    @Column(name = "pos_request_fingerprint", length = 64)
    private String posRequestFingerprint;

    public void addLine(InvoiceLine line) {
        lines.add(line);
        line.setInvoice(this);
    }

    /**
     * Balance still to be settled (amount payable - received), never negative.
     * This is the amount the customer still owes - not the invoice total.
     */
    /**
     * New debt this invoice adds against the client's credit limit. An advance invoice is paid on the spot by its
     * own receipt ({@code docs/ADIANTAMENTOS_SPEC.md}), so its lines never count against the limit.
     */
    public BigDecimal creditExposure() {
        BigDecimal advances = lines.stream()
                .filter(l -> l.getProduct() != null && mz.multicore.erp.modules.advances.AdvancePayments.isSystemSku(l.getProduct().getSku()))
                .map(l -> l.getLineTotal() == null ? BigDecimal.ZERO : l.getLineTotal())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return safeTotal().subtract(advances).max(BigDecimal.ZERO);
    }

    public BigDecimal outstandingAmount() {
        BigDecimal remaining = payableTotal().subtract(safePaid());
        return remaining.compareTo(BigDecimal.ZERO) > 0 ? remaining : BigDecimal.ZERO;
    }

    /**
     * What the customer may still get back in money: what they paid beyond what they now owe (after notes), less
     * what was already refunded. A sale on credit that was never paid has nothing to refund: the note lowers the debt.
     */
    public BigDecimal refundableAmount() {
        BigDecimal refunded = refundedAmount == null ? BigDecimal.ZERO : refundedAmount;
        return safePaid().subtract(payableTotal()).subtract(refunded).max(BigDecimal.ZERO);
    }

    /** Records money given back, never more than {@link #refundableAmount()}; returns this invoice to be saved. */
    public Invoice registerRefund(BigDecimal amount) {
        BigDecimal refundable = refundableAmount();
        if (amount.compareTo(refundable) > 0) {
            throw new BusinessRuleException("Só pode devolver " + mz.multicore.erp.architecture.format.DisplayNumbers.money(refundable)
                    + " MT em dinheiro ou vale nesta fatura (o cliente não pagou mais do que isso); use o método Crédito para abater o resto à dívida.");
        }
        refundedAmount = (refundedAmount == null ? BigDecimal.ZERO : refundedAmount).add(amount).setScale(2, java.math.RoundingMode.HALF_UP);
        return this;
    }

    /** Invoice total adjusted by approved credit and debit notes. */
    public BigDecimal payableTotal() {
        return safeTotal().add(noteAdjustment == null ? BigDecimal.ZERO : noteAdjustment);
    }

    /** Records the effect of an approved note and recalculates the status of a completed sale. */
    public void applyNoteAdjustment(BigDecimal delta) {
        BigDecimal current = noteAdjustment == null ? BigDecimal.ZERO : noteAdjustment;
        noteAdjustment = current.add(delta).setScale(2, java.math.RoundingMode.HALF_UP);
        if (status != null && status.isRealisedSale()) status = deriveStatusFromPayments();
    }

    /**
     * Is a sale: everything except the imported "Saldo Inicial", which is not a fiscal document and stays out of SAF-T, VAT and
     * the sales and revenue reports (IMPORTACAO_DADOS_SPEC §5.2). It is still collected like an invoice.
     */
    public boolean isSale() {
        return documentKind != InvoiceDocumentKind.OPENING_BALANCE;
    }

    /** Completed sale that counts toward sales, revenue and VAT: it is a sale and its status is that of a completed sale. */
    public boolean countsAsSale() {
        return isSale() && status != null && status.isRealisedSale();
    }

    /**
     * How the document identifies itself in a receipt: "Fatura FT-…" or, for the Saldo Inicial, "Saldo Inicial SI-… (nº
     * original)" - it is not a fiscal invoice and the customer recognises it by the old system's number (SPEC §5.2).
     */
    public String collectionLabel() {
        if (isSale()) return "Fatura " + invoiceNumber;
        return "Saldo Inicial " + invoiceNumber + (originalNumber == null ? "" : " (" + originalNumber + ")");
    }

    /** Document date: {@code documentDate} when present (Saldo Inicial), otherwise the civil date of {@code createdAt}. */
    public LocalDate issueDate() {
        if (documentDate != null) return documentDate;
        return getCreatedAt() == null ? null : getCreatedAt().toLocalDate();
    }

    /**
     * <b>Single source</b> of the due date: term agreed with the customer counted from issuance.
     * A zero term (payment on the spot) falls due on the same day. Documents prior to V35 have no
     * stored {@code dueDate} - they fall back to immediate due, which is the conservative reading.
     */
    public LocalDate effectiveDueDate() {
        if (dueDate != null) return dueDate;
        return issueDate();
    }

    /**
     * Sets the due date at issuance. Called by the three entry points that create invoices (POS, invoicing
     * and invoiced order) so the customer's term is not reimplemented in each one.
     *
     * @param issueDate issue date
     * @param explicit  due date chosen by the operator; {@code null} uses the customer's term
     */
    public void assignDueDate(LocalDate issueDate, LocalDate explicit) {
        if (issueDate == null) throw new BusinessRuleException("Data de emissão obrigatória para calcular o vencimento.");
        if (explicit != null) {
            if (explicit.isBefore(issueDate)) {
                throw new BusinessRuleException("O vencimento não pode ser anterior à data de emissão.");
            }
            this.dueDate = explicit;
            return;
        }
        int terms = client == null ? 0 : client.effectivePaymentTermsDays();
        this.dueDate = issueDate.plusDays(terms);
    }

    /**
     * Days overdue at the given date. Zero when there is nothing to collect (paid, cancelled, still awaiting
     * approval) or when it is still within term - only what is <b>collectible</b> counts as overdue.
     */
    public int daysOverdue(LocalDate today) {
        if (today == null || !status.isCollectable()) return 0;
        if (outstandingAmount().signum() <= 0) return 0;
        LocalDate due = effectiveDueDate();
        if (due == null || !today.isAfter(due)) return 0;
        return (int) ChronoUnit.DAYS.between(due, today);
    }

    /** Escalão de antiguidade à data indicada. */
    public AgingBucket agingBucket(LocalDate today) {
        return AgingBucket.of(daysOverdue(today));
    }

    /**
     * <b>Single source</b> of the payment status of an already issued invoice - the same rule in the
     * POS, receipt issuance and treasury (same pattern as
     * {@code Product.effectiveTaxRate()}).
     *
     * <p>Call only after updating {@code amountPaid}, and only on issued invoices:
     * a cancelled, rejected or awaiting-approval document keeps its status.
     */
    public InvoiceStatus deriveStatusFromPayments() {
        BigDecimal paid = safePaid();
        if (paid.compareTo(payableTotal()) >= 0) return InvoiceStatus.PAID;
        if (paid.compareTo(BigDecimal.ZERO) > 0) return InvoiceStatus.PARTIALLY_PAID;
        return InvoiceStatus.APPROVED; // fiado — emitida e por receber
    }

    private BigDecimal safeTotal() {
        return totalAmount == null ? BigDecimal.ZERO : totalAmount;
    }

    private BigDecimal safePaid() {
        return amountPaid == null ? BigDecimal.ZERO : amountPaid;
    }
}
