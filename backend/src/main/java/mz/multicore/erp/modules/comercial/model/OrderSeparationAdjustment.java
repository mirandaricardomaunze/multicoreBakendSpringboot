package mz.multicore.erp.modules.comercial.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;

import java.math.BigDecimal;

/**
 * One line of the picking adjustment sheet: after a manager changes an order that was already in
 * picking or picked, it tells the warehouse how much is still to be fetched and how much must go back on the shelf.
 * Each change stores a new {@code revision}; the sheet always prints the latest.
 */
@Entity
@Table(name = "customer_order_separation_adjustments",
        indexes = @Index(name = "idx_order_sep_adj_order_revision", columnList = "order_id,revision"))
@Getter
@Setter
public class OrderSeparationAdjustment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, updatable = false)
    private Order order;

    @Column(name = "revision", nullable = false, updatable = false)
    private int revision;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;

    @Column(name = "quantity_to_pick", nullable = false, precision = 12, scale = 3, updatable = false)
    private BigDecimal quantityToPick = BigDecimal.ZERO;

    @Column(name = "quantity_to_return", nullable = false, precision = 12, scale = 3, updatable = false)
    private BigDecimal quantityToReturn = BigDecimal.ZERO;
}
