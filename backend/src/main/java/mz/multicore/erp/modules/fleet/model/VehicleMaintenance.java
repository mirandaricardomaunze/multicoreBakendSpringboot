package mz.multicore.erp.modules.fleet.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One maintenance done on a fleet vehicle (V184). */
@Entity
@Table(name = "fleet_vehicle_maintenance")
@Getter
@Setter
public class VehicleMaintenance extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @Enumerated(EnumType.STRING)
    @Column(name = "maintenance_type", nullable = false, length = 20)
    private MaintenanceType type;

    @Column(name = "service_date", nullable = false)
    private LocalDate serviceDate;

    @Column(name = "odometer_km", nullable = false, precision = 15, scale = 2)
    private BigDecimal odometerKm;

    @Column(name = "workshop", length = 150)
    private String workshop;

    @Column(name = "description", nullable = false, length = 300)
    private String description;

    @Column(name = "cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal cost;
}
