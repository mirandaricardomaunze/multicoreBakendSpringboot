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

    /** Nome do comprador a mostrar no recibo. Para vendas de balcão (walk-in) guarda o nome
     *  escrito pelo operador; quando nulo, o recibo usa o nome do cliente registado. */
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

    /** Guia que expediu a mercadoria. Com ela, o stock já saiu e a fatura não o volta a mover. */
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
     * Data-limite de pagamento. Sem ela não se sabe o que está <b>em atraso</b> — só o que está
     * por receber. Nula nos documentos anteriores à V35: {@link #effectiveDueDate()} trata disso.
     */
    @Column(name = "due_date")
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private InvoiceStatus status = InvoiceStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "sales_channel", nullable = false)
    private SalesChannel salesChannel = SalesChannel.MANUAL;

    /** Venda ou "Saldo Inicial" importado (IMPORTACAO_DADOS_SPEC §5.2). */
    @Enumerated(EnumType.STRING)
    @Column(name = "document_kind", nullable = false, length = 20,
            columnDefinition = "varchar(20) default 'SALE' not null")
    private InvoiceDocumentKind documentKind = InvoiceDocumentKind.SALE;

    /** Número da factura no sistema antigo; só no Saldo Inicial, onde com o cliente forma a chave da importação. */
    @Column(name = "original_number", length = 60)
    private String originalNumber;

    /**
     * Data do documento quando não é a do registo: no Saldo Inicial é a data da factura antiga. Nula nas vendas, que
     * são datadas pela emissão ({@link #issueDate()}).
     */
    @Column(name = "document_date")
    private LocalDate documentDate;

    /** Descrição livre do Saldo Inicial, trazida do ficheiro importado. */
    @Column(name = "description", length = 300)
    private String description;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<InvoiceLine> lines = new ArrayList<>();

    @Column(name = "rejection_reason")
    private String rejectionReason;

    /** Referência única de contingência (ex.: CONT-20260917-192000-A1B2) gravada quando emitida offline. */
    @Column(name = "contingency_reference", length = 60)
    private String contingencyReference;

    /** SHA-256 do pedido POS associado à chave de idempotência. Impede reutilizar a mesma chave
     * com linhas, pagamentos ou contexto diferentes. */
    @Column(name = "pos_request_fingerprint", length = 64)
    private String posRequestFingerprint;

    public void addLine(InvoiceLine line) {
        lines.add(line);
        line.setInvoice(this);
    }

    /**
     * Saldo por liquidar (valor a pagar − recebido), nunca negativo.
     * É este o valor que o cliente ainda deve — não o total da fatura.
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

    /** Total da fatura corrigido pelas notas de crédito e de débito aprovadas. */
    public BigDecimal payableTotal() {
        return safeTotal().add(noteAdjustment == null ? BigDecimal.ZERO : noteAdjustment);
    }

    /** Regista o efeito de uma nota aprovada e recalcula o estado de uma venda realizada. */
    public void applyNoteAdjustment(BigDecimal delta) {
        BigDecimal current = noteAdjustment == null ? BigDecimal.ZERO : noteAdjustment;
        noteAdjustment = current.add(delta).setScale(2, java.math.RoundingMode.HALF_UP);
        if (status != null && status.isRealisedSale()) status = deriveStatusFromPayments();
    }

    /**
     * É uma venda: tudo menos o "Saldo Inicial" importado, que não é documento fiscal e fica fora do SAF-T, do IVA e
     * dos relatórios de vendas e receita (IMPORTACAO_DADOS_SPEC §5.2). Continua a ser cobrado como uma factura.
     */
    public boolean isSale() {
        return documentKind != InvoiceDocumentKind.OPENING_BALANCE;
    }

    /** Venda realizada que conta nas vendas, na receita e no IVA: é venda e o estado é de venda realizada. */
    public boolean countsAsSale() {
        return isSale() && status != null && status.isRealisedSale();
    }

    /**
     * Como o documento se identifica num recebimento: "Fatura FT-…" ou, no Saldo Inicial, "Saldo Inicial SI-… (nº
     * original)" — não é factura fiscal e o cliente reconhece-o pelo número do sistema antigo (SPEC §5.2).
     */
    public String collectionLabel() {
        if (isSale()) return "Fatura " + invoiceNumber;
        return "Saldo Inicial " + invoiceNumber + (originalNumber == null ? "" : " (" + originalNumber + ")");
    }

    /** Data do documento: a {@code documentDate} quando existe (Saldo Inicial), senão a data civil do {@code createdAt}. */
    public LocalDate issueDate() {
        if (documentDate != null) return documentDate;
        return getCreatedAt() == null ? null : getCreatedAt().toLocalDate();
    }

    /**
     * <b>Fonte única</b> do vencimento: prazo acordado com o cliente contado a partir da emissão.
     * Prazo zero (pronto pagamento) vence no próprio dia. Documentos anteriores à V35 não têm
     * {@code dueDate} gravada — caem no vencimento imediato, que é a leitura conservadora.
     */
    public LocalDate effectiveDueDate() {
        if (dueDate != null) return dueDate;
        return issueDate();
    }

    /**
     * Define o vencimento na emissão. Chamada pelas três portas que criam faturas (POS, faturação
     * e encomenda facturada) para que o prazo do cliente não seja reimplementado em cada uma.
     *
     * @param issueDate data de emissão
     * @param explicit  vencimento escolhido pelo operador; {@code null} usa o prazo do cliente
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
     * Dias de atraso à data indicada. Zero quando não há nada a receber (paga, anulada, ainda por
     * aprovar) ou quando ainda está dentro do prazo — só conta atraso o que é <b>cobrável</b>.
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
     * <b>Fonte única</b> do estado de pagamento de uma fatura já emitida — a mesma regra no
     * POS, na emissão de recibo e na tesouraria (mesmo padrão de
     * {@code Product.effectiveTaxRate()}).
     *
     * <p>Chamar só depois de actualizar {@code amountPaid}, e só sobre faturas emitidas:
     * um documento anulado, rejeitado ou à espera de aprovação mantém o seu estado.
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
