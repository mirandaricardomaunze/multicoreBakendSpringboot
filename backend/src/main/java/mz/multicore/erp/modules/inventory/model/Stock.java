package mz.multicore.erp.modules.inventory.model;

import mz.multicore.erp.modules.comercial.model.Product;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import mz.multicore.erp.modules.inventory.service.StockAvailabilityPublisher;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "stocks", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"product_id", "warehouse_id"})
})
@EntityListeners(StockAvailabilityPublisher.class)
@Getter
@Setter
public class Stock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Optimistic locking: protege o saldo de quantidade contra lost updates em vendas/entradas concorrentes.
    @Version
    @Column(name = "version")
    private Long version;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Column(name = "quantity", nullable = false, precision = 12, scale = 3)
    private BigDecimal quantity = BigDecimal.ZERO;

    /**
     * Quantity as it was in the database when the transaction picked up this row (read, or zero when the row is
     * created). Used only to know, before commit, whether availability crossed zero and to notify with
     * {@code StockAvailabilityChangedEvent} (WH-02). Not a column.
     */
    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal quantityAtStart;

    /** Remembers the quantity the transaction started with (when reading the row, or zero when creating it). */
    public void rememberQuantityAtStart(BigDecimal value) {
        quantityAtStart = value == null ? BigDecimal.ZERO : value;
    }

    /** Quantity the transaction started with; the current one when nothing was remembered. */
    public BigDecimal quantityAtStart() {
        return quantityAtStart == null ? quantity : quantityAtStart;
    }
}
