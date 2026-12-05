package mz.multicore.erp.modules.comercial.repository;

import mz.multicore.erp.modules.comercial.model.OrderSeparationAdjustment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OrderSeparationAdjustmentRepository extends JpaRepository<OrderSeparationAdjustment, Long> {

    @Query("select coalesce(max(a.revision), 0) from OrderSeparationAdjustment a where a.order.id = :orderId")
    int findLatestRevision(@Param("orderId") Long orderId);

    List<OrderSeparationAdjustment> findByOrderIdAndRevisionOrderByIdAsc(Long orderId, int revision);
}
