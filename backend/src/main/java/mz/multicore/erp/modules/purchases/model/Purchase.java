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

    /** Warehouse where the goods entered; empty on the Supplier Opening Balance, which does not move stock. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warehouse_id")
    private Warehouse warehouse;

    /** Compra ou "Saldo Inicial Fornecedor" importado (IMPORTACAO_DADOS_SPEC §5.3). */
    @Enumerated(EnumType.STRING)
    @Column(name = "document_kind", nullable = false, length = 20,
            columnDefinition = "varchar(20) default 'PURCHASE' not null")
    private PurchaseDocumentKind documentKind = PurchaseDocumentKind.PURCHASE;

    /** Invoice number in the legacy system; only on the Opening Balance, where together with the supplier it forms the import key. */
    @Column(name = "original_number", length = 60)
    private String originalNumber;

    /** Due date: from the supplier invoice (date + supplier's payment term, V182) or from the legacy invoice on the Opening Balance. */
    @Column(name = "due_date")
    private LocalDate dueDate;

    /** Number of the invoice issued by the supplier; unique per supplier among non-voided purchases (V182). */
    @Column(name = "supplier_invoice_number", length = 60)
    private String supplierInvoiceNumber;

    /** Supplier invoice date (V182). */
    @Column(name = "supplier_invoice_date")
    private LocalDate supplierInvoiceDate;

    /** Free-text description of the Supplier Opening Balance, taken from the imported file. */
    @Column(name = "description", length = 300)
    private String description;

    /** Order whose receipt created this purchase; empty on a direct purchase. */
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

    /** Amount returned to the supplier (DF notes): reduces what is owed. */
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
     * Paid in base currency, at the document rate. Once the debt is settled, it is exactly the total in base currency
     * minus the returned amount, with no cent residue (SPEC §3.4).
     */
    /** Id of the receiving warehouse, or {@code null} (Opening Balance): gives the cost centre of the postings (CC-05). */
    public Long warehouseId() {
        return warehouse == null ? null : warehouse.getId();
    }

    @Transient
    public BigDecimal getBaseAmountPaid() {
        if (getOutstanding().signum() == 0) return baseTotal().subtract(toBaseAmount(orZero(returnedAmount)));
        return toBaseAmount(orZero(amountPaid));
    }

    /** Debt in base currency, at the document rate: the one that accompanies {@link #getOutstanding()} (SPEC §3.3). */
    @Transient
    public BigDecimal getBaseOutstanding() {
        if (getOutstanding().signum() == 0) return toBaseAmount(BigDecimal.ZERO);
        BigDecimal out = baseTotal().subtract(getBaseAmountPaid()).subtract(toBaseAmount(orZero(returnedAmount)));
        return out.signum() > 0 ? out : toBaseAmount(BigDecimal.ZERO);
    }

    /**
     * Applies a payment in the document currency and returns how much the debt decreased in base currency, at the
     * document rate: the difference of the base-currency balance before and after. For partial payments it is the
     * amount × document rate over the accumulated paid amount (the same balance accounts payable show); the payment
     * that settles the debt reduces exactly what remained, with no cent residue (SPEC §3.4).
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
     * Whether this is a purchase: everything except the imported "Saldo Inicial Fornecedor", which is not a fiscal
     * document and stays outside deductible VAT (IMPORTACAO_DADOS_SPEC §5.3). It is still paid like a purchase.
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
     * Purchase of goods received into a warehouse: neither the Supplier Opening Balance nor the debt of an import
     * cost line, which carry no items (MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC §4.1).
     */
    public boolean isGoodsPurchase() {
        return documentKind == PurchaseDocumentKind.PURCHASE;
    }

    /**
     * How the document identifies itself in a payment: "Compra CP-…", "Custos de Importação CI-…" or, on the Supplier
     * Opening Balance, "Saldo Inicial Fornecedor SIF-… (nº original)" — the supplier recognises it by the legacy
     * system's number (SPEC §5.3).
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
