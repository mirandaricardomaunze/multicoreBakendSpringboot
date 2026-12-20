package mz.multicore.erp.modules.inventory.model;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "warehouses")
@Getter
@Setter
public class Warehouse extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "location")
    private String location;

    @Column(name = "warehouse_number")
    private String warehouseNumber;

    @Column(name = "capacity", precision = 12, scale = 3)
    private BigDecimal capacity;

    /** Active: an inactive warehouse does not appear in operational flows (but keeps its history). */
    @Column(name = "active", nullable = false)
    private boolean active = true;

    /** Warehouse type/function (Store, Depot, Central, Transit). */
    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 20)
    private WarehouseType type = WarehouseType.STORE;

    /** Whether this location can sell at the counter (POS). A pure depot usually has this set to false. */
    @Column(name = "allows_sales", nullable = false)
    private boolean allowsSales = true;

    /** Responsável / gestor do armazém. */
    @Column(name = "manager")
    private String manager;

    /** Telefone / contacto do local. */
    @Column(name = "phone")
    private String phone;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    /**
     * Sales warehouse: active, allows sales and is not a transit warehouse. This is where the public API shows stock and where the
     * stock webhooks look (docs/API_PUBLICA_WEBHOOKS_SPEC.md §3.3.1, §4.2.1).
     */
    public boolean isSalesWarehouse() {
        return active && allowsSales && type != WarehouseType.TRANSIT;
    }
}
