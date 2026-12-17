package mz.multicore.erp.modules.promotions.repository;

import mz.multicore.erp.modules.promotions.model.Promotion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface PromotionRepository extends JpaRepository<Promotion, Long> {

    @Query("SELECT p FROM Promotion p LEFT JOIN FETCH p.product LEFT JOIN FETCH p.category " +
            "WHERE p.company.id = :companyId ORDER BY p.active DESC, p.endDate DESC")
    List<Promotion> findByCompany(@Param("companyId") Long companyId);

    /** Promotions that are active and within the validity window at the given date (to apply on a sale). */
    @Query("SELECT p FROM Promotion p LEFT JOIN FETCH p.product LEFT JOIN FETCH p.category " +
            "WHERE p.company.id = :companyId AND p.active = true " +
            "AND p.startDate <= :date AND p.endDate >= :date")
    List<Promotion> findActiveByCompany(@Param("companyId") Long companyId,
                                        @Param("date") LocalDate date);
}
