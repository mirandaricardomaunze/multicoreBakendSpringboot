package mz.multicore.erp.modules.accounting.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;

/**
 * Cost center of a company (docs/CENTROS_CUSTO_ORCAMENTO_SPEC.md §3.1): each warehouse/store has its own
 * ({@link CostCenterType#WAREHOUSE}, follows the warehouse) and the manager creates manual centers. Posting lines of
 * classes 6 and 7 are tagged with the center that generated them.
 */
@Entity
@Table(name = "cost_centers", uniqueConstraints = @UniqueConstraint(
        name = "uk_cost_centers_company_code", columnNames = {"company_id", "code"}))
@Getter
@Setter
public class CostCenter extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    /** Unique within the company; for a warehouse center it is the warehouse code. */
    @Column(name = "code", nullable = false, length = 20)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private CostCenterType type;

    /** Armazém ligado; só em centros {@link CostCenterType#WAREHOUSE}. */
    @Column(name = "warehouse_id")
    private Long warehouseId;

    /** Centro inactivo não aceita lançamentos novos. */
    @Column(name = "active", nullable = false)
    private boolean active = true;

    /** Company default center (one per company; created as {@code ADM}); used when the posting has no warehouse. */
    @Column(name = "default_center", nullable = false)
    private boolean defaultCenter;

    public boolean belongsTo(Long companyId) {
        return company != null && company.getId() != null && company.getId().equals(companyId);
    }
}
