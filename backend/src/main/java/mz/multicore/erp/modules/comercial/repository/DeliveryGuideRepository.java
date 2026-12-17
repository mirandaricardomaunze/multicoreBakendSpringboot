package mz.multicore.erp.modules.comercial.repository;

import mz.multicore.erp.modules.comercial.model.DeliveryGuide;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DeliveryGuideRepository extends JpaRepository<DeliveryGuide, Long> {

    List<DeliveryGuide> findByCompanyId(Long companyId);

    Optional<DeliveryGuide> findByCompanyIdAndInvoiceId(Long companyId, Long invoiceId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from DeliveryGuide g where g.id = :id and g.company.id = :companyId")
    Optional<DeliveryGuide> findForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    /** Loads the guide with its lines (for decision/printing), ensuring company scope. */
    @Query("select distinct g from DeliveryGuide g left join fetch g.lines "
            + "where g.id = :id and g.company.id = :companyId")
    Optional<DeliveryGuide> findByIdWithLinesAndCompanyId(@Param("id") Long id,
                                                          @Param("companyId") Long companyId);

    /** Approved guides with delivery scheduled for the day, in the given company (delivery schedule). */
    @Query("select g from DeliveryGuide g left join fetch g.client where g.company.id = :companyId "
            + "and g.scheduledDate = :day and g.status = mz.multicore.erp.modules.comercial.model.DeliveryGuideStatus.APPROVED "
            + "and g.deliveryStatus <> mz.multicore.erp.modules.comercial.model.DeliveryStatus.UNSCHEDULED")
    List<DeliveryGuide> findScheduledForDay(@Param("companyId") Long companyId, @Param("day") LocalDate day);
}
