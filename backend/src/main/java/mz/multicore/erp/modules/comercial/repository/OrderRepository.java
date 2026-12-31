package mz.multicore.erp.modules.comercial.repository;

import mz.multicore.erp.modules.comercial.model.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByCompanyId(Long companyId);

    @org.springframework.data.jpa.repository.Query(
            value = "SELECT o FROM Order o LEFT JOIN FETCH o.client LEFT JOIN FETCH o.businessUnit WHERE o.company.id = :companyId ORDER BY o.createdAt DESC",
            countQuery = "SELECT count(o) FROM Order o WHERE o.company.id = :companyId")
    org.springframework.data.domain.Page<Order> findPageByCompanyId(
            @org.springframework.data.repository.query.Param("companyId") Long companyId,
            org.springframework.data.domain.Pageable pageable);

    /** Same page, only with the orders of one creator ({@code creator} trimmed and in lower case; empty = none). */
    @org.springframework.data.jpa.repository.Query(
            value = "SELECT o FROM Order o LEFT JOIN FETCH o.client LEFT JOIN FETCH o.businessUnit WHERE o.company.id = :companyId"
                    + " AND :creator <> '' AND LOWER(TRIM(o.createdBy)) = :creator ORDER BY o.createdAt DESC",
            countQuery = "SELECT count(o) FROM Order o WHERE o.company.id = :companyId"
                    + " AND :creator <> '' AND LOWER(TRIM(o.createdBy)) = :creator")
    org.springframework.data.domain.Page<Order> findPageByCompanyIdAndCreator(
            @org.springframework.data.repository.query.Param("companyId") Long companyId,
            @org.springframework.data.repository.query.Param("creator") String creator,
            org.springframework.data.domain.Pageable pageable);

    /** Orders not yet invoiced - used by the "Faturar Encomenda" dialog. */
    List<Order> findByCompanyIdAndStatusAndInvoiceIdIsNull(Long companyId, String status);
    /** Orders still to invoice in the given statuses, filtered by number or customer name ({@code term} in lower case; empty = all). */
    @org.springframework.data.jpa.repository.Query("SELECT o FROM Order o LEFT JOIN o.client c WHERE o.company.id = :companyId"
            + " AND o.status IN :statuses AND o.invoiceId IS NULL AND (:term = ''"
            + " OR LOWER(o.orderNumber) LIKE CONCAT('%', :term, '%') OR LOWER(c.name) LIKE CONCAT('%', :term, '%'))"
            + " ORDER BY o.createdAt DESC")
    List<Order> searchOpen(@org.springframework.data.repository.query.Param("companyId") Long companyId,
                           @org.springframework.data.repository.query.Param("statuses") java.util.Collection<String> statuses,
                           @org.springframework.data.repository.query.Param("term") String term);

    /** Orders from the given origin, in the given statuses, created before the given instant (automatic cancellation). */
    List<Order> findByCompanyIdAndOriginAndStatusInAndCreatedAtBefore(Long companyId,
            mz.multicore.erp.modules.comercial.model.OrderOrigin origin, java.util.Collection<String> statuses,
            java.time.LocalDateTime createdBefore);

    /** Orders from the given origin outside the given statuses and without an invoice, most recent first (online store alert). */
    List<Order> findByCompanyIdAndOriginAndStatusNotInAndInvoiceIdIsNullOrderByCreatedAtDesc(Long companyId,
            mz.multicore.erp.modules.comercial.model.OrderOrigin origin, java.util.Collection<String> statuses);

    Optional<Order> findByCompanyIdAndIdempotencyKey(Long companyId, String idempotencyKey);
    Optional<Order> findByCompanyIdAndOrderNumber(Long companyId, String orderNumber);
    Optional<Order> findFirstByCompanyIdAndInvoiceId(Long companyId, Long invoiceId);
    Optional<Order> findFirstByInvoiceId(Long invoiceId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT o FROM Order o WHERE o.id = :id AND o.company.id = :companyId")
    Optional<Order> findForUpdate(@org.springframework.data.repository.query.Param("id") Long id,
                                  @org.springframework.data.repository.query.Param("companyId") Long companyId);
}
