package mz.multicore.erp.modules.inventory.model;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Persistent <b>inventory count</b> session (blind count + reconciliation). Starts as
 * {@code DRAFT} with one line per warehouse item; counts can be saved and resumed
 * later. On apply, each counted line generates a stock adjustment (via {@code InventoryService}) and
 * the session becomes {@code APPLIED}, leaving an auditable history (system vs counted per item).
 */
@Entity
@Table(name = "inventory_counts")
@Getter
@Setter
public class InventoryCount extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private InventoryCountStatus status = InventoryCountStatus.DRAFT;

    @Column(name = "note", length = 500)
    private String note;

    /** Momento em que a sessão foi aplicada (ajustes lançados). Null enquanto DRAFT/CANCELLED. */
    @Column(name = "applied_at")
    private LocalDateTime appliedAt;

    /** Quem aplicou (username). Null enquanto DRAFT/CANCELLED. */
    @Column(name = "applied_by")
    private String appliedBy;

    @OneToMany(mappedBy = "inventoryCount", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<InventoryCountLine> lines = new ArrayList<>();
}
