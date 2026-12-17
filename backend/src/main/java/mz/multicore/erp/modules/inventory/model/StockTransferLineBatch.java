package mz.multicore.erp.modules.inventory.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Batch portion of a transfer line that left the source and is in transit.
 * Recorded at dispatch and credited at the destination on receipt.
 */
@Entity
@Table(name = "stock_transfer_line_batches")
@Getter
@Setter
public class StockTransferLineBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transfer_line_id", nullable = false)
    private StockTransferLine line;

    @Column(name = "batch_number", nullable = false, length = 120)
    private String batchNumber;

    @Column(name = "expiration_date")
    private LocalDate expirationDate;

    @Column(name = "quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal quantity;

    /** Part of this portion that entered the destination; the remainder went back to the source. */
    @Column(name = "received_quantity", precision = 14, scale = 3)
    private BigDecimal receivedQuantity;
}
