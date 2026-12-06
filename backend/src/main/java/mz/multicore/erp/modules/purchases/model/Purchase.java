package mz.multicore.erp.modules.purchases.model;

import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "purchases", uniqueConstraints = {
        @UniqueConstraint(name = "uk_purchases_company_number", columnNames = {"company_id", "purchase_number"}),
        @UniqueConstraint(name = "uk_purchases_company_supplier_original",
                columnNames = {"company_id", "supplier_id", "original_number"})})
@Getter
@Setter
public class Purchase extends CurrencyDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "purchase_number", nullable = false)
    private String purchaseNumber; // e.g. V/FT-2026/1

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    /** Armazém onde a mercadoria entrou; vazio no Saldo Inicial Fornecedor, que não movimenta stock. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warehouse_id")
    private Warehouse warehouse;

    /** Compra ou "Saldo Inicial Fornecedor" importado (IMPORTACAO_DADOS_SPEC §5.3). */
    @Enumerated(EnumType.STRING)
    @Column(name = "document_kind", nullable = false, length = 20,
            columnDefinition = "varchar(20) default 'PURCHASE' not null")
    private PurchaseDocumentKind documentKind = PurchaseDocumentKind.PURCHASE;

    /** Número da factura no sistema antigo; só no Saldo Inicial, onde com o fornecedor forma a chave da importação. */
    @Column(name = "original_number", length = 60)
    private String originalNumber;

    /** Vencimento: da factura do fornecedor (data + prazo do fornecedor, V182) ou da factura antiga no Saldo Inicial. */
    @Column(name = "due_date")
    private LocalDate dueDate;

    /** Número da factura emitida pelo fornecedor; único por fornecedor entre compras não anuladas (V182). */
    @Column(name = "supplier_invoice_number", length = 60)
    private String supplierInvoiceNumber;

    /** Data da factura do fornecedor (V182). */
    @Column(name = "supplier_invoice_date")
    private LocalDate supplierInvoiceDate;

    /** Descrição livre do Saldo Inicial Fornecedor, trazida do ficheiro importado. */
    @Column(name = "description", length = 300)
    private String description;

    /** Encomenda cuja recepção criou esta compra; vazio na compra directa. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_order_id")
    private PurchaseOrder purchaseOrder;

    @Column(name = "purchase_date", nullable = false)
    private LocalDateTime purchaseDate = LocalDateTime.now();

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "tax_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal taxAmount;

    @Column(name = "amount_paid", nullable = false, precision = 12, scale = 2)
    private BigDecimal amountPaid = BigDecimal.ZERO;

    @Column(name = "status", nullable = false)
    private String status = "COMPLETED"; // COMPLETED, CANCELLED

    /** Valor devolvido ao fornecedor (notas DF): abate ao que se deve. */
    @Column(name = "returned_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal returnedAmount = BigDecimal.ZERO;

    @Transient
    public BigDecimal getOutstanding() {
        BigDecimal total = totalAmount == null ? BigDecimal.ZERO : totalAmount;
        BigDecimal paid = amountPaid == null ? BigDecimal.ZERO : amountPaid;
        BigDecimal returned = returnedAmount == null ? BigDecimal.ZERO : returnedAmount;
        BigDecimal out = total.subtract(returned).subtract(paid);
        return out.signum() > 0 ? out : BigDecimal.ZERO;
    }

    /**
     * Pago em moeda base, ao câmbio do documento. Liquidada a dívida, é exactamente o total em moeda base menos o
     * devolvido, sem resíduos de cêntimos (SPEC §3.4).
     */
    /** Id do armazém de entrada, ou {@code null} (Saldo Inicial): dá o centro de custo dos lançamentos (CC-05). */
    public Long warehouseId() {
        return warehouse == null ? null : warehouse.getId();
    }

    @Transient
    public BigDecimal getBaseAmountPaid() {
        if (getOutstanding().signum() == 0) return baseTotal().subtract(toBaseAmount(orZero(returnedAmount)));
        return toBaseAmount(orZero(amountPaid));
    }

    /** Dívida em moeda base, ao câmbio do documento: a que acompanha {@link #getOutstanding()} (SPEC §3.3). */
    @Transient
    public BigDecimal getBaseOutstanding() {
        if (getOutstanding().signum() == 0) return toBaseAmount(BigDecimal.ZERO);
        BigDecimal out = baseTotal().subtract(getBaseAmountPaid()).subtract(toBaseAmount(orZero(returnedAmount)));
        return out.signum() > 0 ? out : toBaseAmount(BigDecimal.ZERO);
    }

    /**
     * Abate um pagamento na moeda do documento e devolve quanto a dívida baixou em moeda base, ao câmbio do
     * documento: a diferença do saldo em moeda base antes e depois. Nos parciais é o valor × câmbio do documento
     * sobre o pago acumulado (o mesmo saldo que contas a pagar mostram); o pagamento que liquida baixa exactamente o
     * que restava, sem resíduos de cêntimos (SPEC §3.4).
     */
    public BigDecimal applyPayment(BigDecimal documentAmount) {
        BigDecimal before = getBaseOutstanding();
        amountPaid = orZero(amountPaid).add(documentAmount);
        return before.subtract(getBaseOutstanding());
    }

    private static BigDecimal orZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /**
     * É uma compra: tudo menos o "Saldo Inicial Fornecedor" importado, que não é documento fiscal e fica fora do IVA
     * dedutível (IMPORTACAO_DADOS_SPEC §5.3). Continua a ser pago como uma compra.
     */
    /** The due date; older purchases without one fall due at the purchase date plus the supplier's term. */
    public LocalDate effectiveDueDate() {
        if (dueDate != null) return dueDate;
        LocalDate base = supplierInvoiceDate != null ? supplierInvoiceDate
                : purchaseDate != null ? purchaseDate.toLocalDate() : LocalDate.now();
        return base.plusDays(supplier == null ? 0 : supplier.getPaymentTermDays());
    }

    public boolean isPurchase() {
        return documentKind != PurchaseDocumentKind.OPENING_BALANCE;
    }

    /**
     * Compra de mercadoria recebida em armazém: nem o Saldo Inicial Fornecedor nem a dívida de uma linha de custos
     * de importação, que não trazem artigos (MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC §4.1).
     */
    public boolean isGoodsPurchase() {
        return documentKind == PurchaseDocumentKind.PURCHASE;
    }

    /**
     * Como o documento se identifica num pagamento: "Compra CP-…", "Custos de Importação CI-…" ou, no Saldo Inicial
     * Fornecedor, "Saldo Inicial Fornecedor SIF-… (nº original)" — o fornecedor reconhece-o pelo número do sistema
     * antigo (SPEC §5.3).
     */
    public String paymentLabel() {
        if (documentKind == PurchaseDocumentKind.LANDED_COST) return "Custos de Importação " + purchaseNumber;
        if (isPurchase()) return "Compra " + purchaseNumber;
        return "Saldo Inicial Fornecedor " + purchaseNumber + (originalNumber == null ? "" : " (" + originalNumber + ")");
    }

    @OneToMany(mappedBy = "purchase", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PurchaseLine> lines = new ArrayList<>();

    public void addLine(PurchaseLine line) {
        lines.add(line);
        line.setPurchase(this);
    }
}
