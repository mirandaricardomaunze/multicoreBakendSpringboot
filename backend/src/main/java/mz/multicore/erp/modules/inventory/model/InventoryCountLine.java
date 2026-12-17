package mz.multicore.erp.modules.inventory.model;

import mz.multicore.erp.modules.comercial.model.Product;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Line of an {@link InventoryCount}: one warehouse item and its count. {@code countedQuantity}
 * stays null until counted (blind count); {@code systemQuantity} stores the system quantity at the
 * time of application (for the variance history). Does not extend BaseEntity; it needs no auditing
 * of its own (the parent session already has it).
 */
@Entity
@Table(name = "inventory_count_lines")
@Getter
@Setter
public class InventoryCountLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inventory_count_id", nullable = false)
    private InventoryCount inventoryCount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    /** Physically counted quantity. Null = not yet counted (left untouched on apply). */
    @Column(name = "counted_quantity")
    private BigDecimal countedQuantity;

    /** System quantity at the time of application (snapshot for the variance history). */
    @Column(name = "system_quantity")
    private BigDecimal systemQuantity;

    @Column(name = "applied", nullable = false)
    private boolean applied = false;
}
