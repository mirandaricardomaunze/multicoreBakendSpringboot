package mz.multicore.erp.modules.pickup.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * One line of a refused provisional slip exactly as the desktop sent it. The invoice line is kept as a plain
 * id (it may not belong to the account) with a snapshot of the article when it was found.
 */
@Entity
@Table(name = "pickup_contingency_incident_lines")
@Getter
@Setter
public class PickupContingencyIncidentLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incident_id", nullable = false)
    private PickupContingencyIncident incident;

    @Column(name = "invoice_line_id", nullable = false)
    private Long invoiceLineId;

    @Column(name = "product_sku", length = 100)
    private String productSku;

    @Column(name = "product_name", length = 255)
    private String productName;

    @Column(name = "unit_code", length = 20)
    private String unitCode;

    @Column(name = "quantity", nullable = false, precision = 18, scale = 3)
    private BigDecimal quantity;
}
