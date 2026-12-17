package mz.multicore.erp.modules.inventory.model;

import mz.multicore.erp.modules.comercial.model.Product;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "stock_transfer_lines")
@Getter
@Setter
public class StockTransferLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transfer_id", nullable = false)
    private StockTransfer transfer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "quantity", nullable = false, precision = 12, scale = 3)
    private BigDecimal quantity;

    @Column(name = "batch_number")
    private String batchNumber;

    /** Batch portions in transit (filled in when dispatching notes that require receipt). */
    @OneToMany(mappedBy = "line", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private java.util.List<StockTransferLineBatch> transitBatches = new java.util.ArrayList<>();

    /** Quantity confirmed at the destination (only notes that require receipt). */
    @Column(name = "received_quantity", precision = 12, scale = 3)
    private BigDecimal receivedQuantity;

    /** Quantity returned to the source because of a receipt discrepancy. */
    @Column(name = "returned_quantity", precision = 12, scale = 3)
    private BigDecimal returnedQuantity;

    /** Quantity lost in transport (broken, stolen): does not return to the source, written off as breakage. */
    @Column(name = "lost_quantity", precision = 12, scale = 3)
    private BigDecimal lostQuantity;

    @Column(name = "discrepancy_reason", length = 200)
    private String discrepancyReason;
}
