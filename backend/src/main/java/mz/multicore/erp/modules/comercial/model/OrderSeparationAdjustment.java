package mz.multicore.erp.modules.comercial.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;

import java.math.BigDecimal;

/**
 * Uma linha da folha de ajuste de separação: depois de um gestor alterar uma encomenda que já estava em
 * separação ou separada, diz ao armazém quanto ainda falta ir buscar e quanto tem de voltar à prateleira.
 * Cada alteração grava uma {@code revision} nova; a folha imprime sempre a última.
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
