package mz.multicore.erp.modules.inventory.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.comercial.model.Product;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "inventory_physical_items")
@Getter
@Setter
@NoArgsConstructor
public class InventoryPhysicalItem extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private InventoryPhysicalSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "product_code", length = 100)
    private String productCode;

    @Column(name = "product_name", length = 255)
    private String productName;

    @Column(name = "barcode", length = 100)
    private String barcode;

    @Column(name = "expected_quantity", nullable = false, precision = 19, scale = 4)
    private BigDecimal expectedQuantity = BigDecimal.ZERO;

    @Column(name = "counted_quantity", nullable = false, precision = 19, scale = 4)
    private BigDecimal countedQuantity = BigDecimal.ZERO;

    @Column(name = "difference", nullable = false, precision = 19, scale = 4)
    private BigDecimal difference = BigDecimal.ZERO;

    @Column(name = "unit_cost", nullable = false, precision = 19, scale = 4)
    private BigDecimal unitCost = BigDecimal.ZERO;

    @Column(name = "financial_impact", nullable = false, precision = 19, scale = 4)
    private BigDecimal financialImpact = BigDecimal.ZERO;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    /** Marca "contado" (SPEC-ICF §5.1): só as linhas marcadas geram acerto no fecho; 0 é contagem válida. */
    @Column(name = "counted", nullable = false, columnDefinition = "boolean default false not null")
    private boolean counted = false;

    @Column(name = "counted_at")
    private LocalDateTime countedAt;

    @Column(name = "counted_by", length = 100)
    private String countedBy;

    /** Regista uma contagem: fixa o contado e marca a linha como contada por quem e quando. */
    public void markCounted(BigDecimal quantity, String countedBy, LocalDateTime countedAt) {
        this.countedQuantity = quantity;
        this.counted = true;
        this.countedBy = countedBy;
        this.countedAt = countedAt;
        recalculate();
    }

    /** Diferença a acertar no fecho: só as linhas contadas mexem no stock. */
    public BigDecimal adjustmentQuantity() {
        return counted ? difference : BigDecimal.ZERO;
    }

    public void recalculate() {
        if (countedQuantity == null) countedQuantity = BigDecimal.ZERO;
        if (expectedQuantity == null) expectedQuantity = BigDecimal.ZERO;
        if (unitCost == null) unitCost = BigDecimal.ZERO;
        this.difference = counted ? countedQuantity.subtract(expectedQuantity) : BigDecimal.ZERO;
        this.financialImpact = difference.multiply(unitCost);
    }
}
