package mz.multicore.erp.modules.support.repository;

import mz.multicore.erp.modules.support.model.SupportTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Support tickets company→platform. Name with the {@code Platform} prefix so as not to collide
 * (bean name) with {@code crm.repository.SupportTicketRepository}, which is something else (support for the
 * company's customers).
 */
@Repository
public interface PlatformSupportTicketRepository extends JpaRepository<SupportTicket, Long> {
    List<SupportTicket> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<SupportTicket> findAllByOrderByCreatedAtDesc();
}
