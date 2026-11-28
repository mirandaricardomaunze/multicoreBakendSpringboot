package mz.multicore.erp.modules.comercial.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** Quantidade devolvida de uma linha da guia (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3). */
@Entity
@Table(name = "site_return_lines")
@Getter
@Setter
public class SiteReturnLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "site_return_id", nullable = false)
    private SiteReturn siteReturn;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "guide_line_id", nullable = false)
    private DeliveryGuideLine guideLine;

    @Column(name = "quantity", nullable = false, precision = 12, scale = 3)
    private BigDecimal quantity;
}
