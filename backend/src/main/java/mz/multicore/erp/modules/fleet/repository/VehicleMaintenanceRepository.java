package mz.multicore.erp.modules.fleet.repository;

import mz.multicore.erp.modules.fleet.model.VehicleMaintenance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VehicleMaintenanceRepository extends JpaRepository<VehicleMaintenance, Long> {

    @Query("SELECT m FROM VehicleMaintenance m JOIN FETCH m.vehicle v WHERE v.id = :vehicleId AND v.company.id = :companyId"
            + " ORDER BY m.serviceDate DESC, m.id DESC")
    List<VehicleMaintenance> findForVehicle(@Param("companyId") Long companyId, @Param("vehicleId") Long vehicleId);

    @Query("SELECT m FROM VehicleMaintenance m JOIN FETCH m.vehicle v WHERE v.company.id = :companyId"
            + " ORDER BY m.serviceDate DESC, m.id DESC")
    List<VehicleMaintenance> findForCompany(@Param("companyId") Long companyId);
}
