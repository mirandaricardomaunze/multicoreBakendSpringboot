package mz.multicore.erp.modules.purchases.model;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.company.model.Company;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Discrepancy between what was ordered from the supplier and what the supplier delivered.
 *
 * <p><b>Why it exists:</b> paying for 100 and receiving 95 is not a big theft — it is 3 bags at a
 * time, every week, for a year. Without one record per occurrence there is no possible claim
 * and no way to tell which supplier delivers badly.
 *
 * <p>One row per occurrence (not an accumulated balance): the date and quantity of that day are
 * the evidence. The <b>value</b> is also stored, because that is what gets claimed.
 */
@Entity
@Table(name = "goods_receipt_discrepancies")
@Getter
@Setter
public class GoodsReceiptDiscrepancy extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_order_id", nullable = false)
    private PurchaseOrder purchaseOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_order_line_id", nullable = false)
    private PurchaseOrderLine purchaseOrderLine;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    /** Supplier, denormalized so the report does not have to traverse the order. */
    @Column(name = "supplier_id")
    private Long supplierId;

    @Column(name = "supplier_name", length = 200)
    private String supplierName;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private DiscrepancyType type;

    @Column(name = "quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal quantity;

    /** Unit price on the order — what was paid (or will be paid) for each unit. */
    @Column(name = "unit_price", precision = 14, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "occurred_on", nullable = false)
    private LocalDate occurredOn;

    /** Already resolved with the supplier (credit note, replacement, forgiven). */
    @Column(name = "resolved", nullable = false)
    private boolean resolved = false;

    @Column(name = "resolution_notes", length = 500)
    private String resolutionNotes;

    /**
     * Value at stake — quantity × unit price. This is the number that gets claimed, and it makes visible how much
     * "being short by 3 every now and then" costs by the end of the year.
     */
    public BigDecimal amount() {
        BigDecimal qty = quantity == null ? BigDecimal.ZERO : quantity;
        BigDecimal price = unitPrice == null ? BigDecimal.ZERO : unitPrice;
        return qty.multiply(price);
    }
}
