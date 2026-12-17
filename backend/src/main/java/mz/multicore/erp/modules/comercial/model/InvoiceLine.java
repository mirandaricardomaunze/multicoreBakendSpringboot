package mz.multicore.erp.modules.comercial.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "invoice_lines")
@Getter
@Setter
public class InvoiceLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "quantity", nullable = false, precision = 12, scale = 3)
    private BigDecimal quantity;

    @Column(name = "unit_price", nullable = false)
    private BigDecimal unitPrice;

    @Column(name = "tax_rate", nullable = false)
    private BigDecimal taxRate; // e.g. 0.23 for 23%

    @Column(name = "line_total", nullable = false)
    private BigDecimal lineTotal;

    @Column(name = "discount_percentage", precision = 5, scale = 2)
    private BigDecimal discountPercentage = BigDecimal.ZERO; // e.g. 10.00 for 10%

    @Column(name = "batch_number")
    private String batchNumber; // Lote

    @Column(name = "serial_number")
    private String serialNumber; // Série

    /**
     * Unit cost <b>at the time of sale</b> - a snapshot, not a reference.
     *
     * <p>The margin used the product's <i>current</i> purchase price: all it took was a supplier price
     * change for the margin of old sales to shift by itself, and the history stopped matching
     * what actually happened. Null on lines prior to V37 - see {@link #effectiveUnitCost()}.
     */
    @Column(name = "unit_cost", precision = 16, scale = 4)
    private BigDecimal unitCost;

    /**
     * Unit cost to use in the margin calculation: the one stored on the line, otherwise the product's current
     * purchase price (same pattern as {@code Product.effectiveTaxRate()}).
     *
     * <p>Falling back to the current price exists only for lines prior to V37, which have no
     * snapshot. For those, the margin remains an <b>estimate</b>.
     */
    public BigDecimal effectiveUnitCost() {
        if (unitCost != null) return unitCost;
        if (product == null || product.getPurchasePrice() == null) return BigDecimal.ZERO;
        return product.getPurchasePrice();
    }

    /** Total cost of the line (unit cost × quantity), never null. */
    public BigDecimal lineCost() {
        BigDecimal qty = quantity == null ? BigDecimal.ZERO : quantity;
        return effectiveUnitCost().multiply(qty);
    }

    /**
     * Legal reason for not charging VAT, frozen at issue so a reprint keeps the text the customer
     * received. Null on taxed lines and on lines issued before V135.
     */
    @Column(name = "exemption_reason", length = 300)
    private String exemptionReason;

    /** Every issuing path (POS, manual, order, guide, quotation) persists here, so the snapshot is taken once. */
    @PrePersist
    void snapshotExemptionReason() {
        if (exemptionReason == null && isVatFree()) {
            exemptionReason = currentProductLegalBasis();
        }
    }

    /** Snapshot, else the product's current legal basis (lines before V135), else null. Only for VAT-free lines. */
    public String effectiveExemptionReason() {
        if (!isVatFree()) return null;
        return exemptionReason != null && !exemptionReason.isBlank() ? exemptionReason : currentProductLegalBasis();
    }

    private boolean isVatFree() {
        return taxRate != null && taxRate.signum() == 0;
    }

    private String currentProductLegalBasis() {
        if (product == null || product.getTaxRate() == null) return null;
        String basis = product.getTaxRate().getLegalBasis();
        return basis == null || basis.isBlank() ? null : basis.trim();
    }
}
