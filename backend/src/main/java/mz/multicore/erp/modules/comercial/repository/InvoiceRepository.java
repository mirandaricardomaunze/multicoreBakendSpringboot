package mz.multicore.erp.modules.comercial.repository;

import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;
import mz.multicore.erp.modules.comercial.model.SalesChannel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    List<Invoice> findByCompanyId(Long companyId);
    Optional<Invoice> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyId(Long companyId);

    /** Saldo equivalente a Invoice.outstandingAmount(), sem materializar o histórico. */
    @Query("""
            select coalesce(sum(coalesce(i.totalAmount, 0) + coalesce(i.noteAdjustment, 0) - coalesce(i.amountPaid, 0)), 0)
            from Invoice i
            where i.company.id = :companyId and i.client.id = :clientId
              and i.status in :statuses
              and coalesce(i.totalAmount, 0) + coalesce(i.noteAdjustment, 0) > coalesce(i.amountPaid, 0)
            """)
    BigDecimal sumOutstandingByClient(@Param("companyId") Long companyId,
                                      @Param("clientId") Long clientId,
                                      @Param("statuses") Collection<InvoiceStatus> statuses);

    @Query("""
            select i from Invoice i left join fetch i.client
            where i.company.id = :companyId and i.status in :statuses
              and coalesce(i.totalAmount, 0) + coalesce(i.noteAdjustment, 0) > coalesce(i.amountPaid, 0)
            """)
    List<Invoice> findOutstandingWithClient(@Param("companyId") Long companyId,
                                          @Param("statuses") Collection<InvoiceStatus> statuses);

    /** Key of the imported Saldo Inicial: customer + original number, within the company (IMPORTACAO_DADOS_SPEC §5.2). */
    boolean existsByCompanyIdAndClientIdAndOriginalNumber(Long companyId, Long clientId, String originalNumber);

    /** Page of the company's invoices, most recent to oldest. */
    Page<Invoice> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);

    /** Same page, only with the invoices of one creator ({@code creator} trimmed and in lower case; empty = none). */
    @Query("""
            select i from Invoice i
            where i.company.id = :companyId
              and :creator <> '' and lower(trim(i.createdBy)) = :creator
            order by i.createdAt desc
            """)
    Page<Invoice> findPageByCompanyIdAndCreator(
            @Param("companyId") Long companyId,
            @Param("creator") String creator,
            Pageable pageable);

    /** Serialises settlement/cancellation of the same invoice and applies the tenant in the SELECT itself. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id = :id and i.company.id = :companyId")
    Optional<Invoice> lockByIdAndCompanyId(@Param("id") Long id, @Param("companyId") Long companyId);

    /** Vendas por canal (ex.: POS), ordenadas pela mais recente. */
    List<Invoice> findByCompanyIdAndSalesChannelOrderByCreatedAtDesc(
            Long companyId, SalesChannel salesChannel);

    /** Page of sales by channel (POS history, which grows every day). */
    Page<Invoice> findByCompanyIdAndSalesChannelOrderByCreatedAtDesc(
            Long companyId, SalesChannel salesChannel, Pageable pageable);

    /*
     * The casts in the nullable date filters below are required by PostgreSQL: without them, "? is null" cannot
     * infer the parameter type and the query fails with "could not determine data type of parameter" (CG-13).
     */

    /** Página de vendas por canal filtrada por intervalo de criação. */
    @Query("""
            select i from Invoice i
            where i.company.id = :companyId
              and i.salesChannel = :salesChannel
              and (cast(:from as LocalDateTime) is null or i.createdAt >= :from)
              and (cast(:to as LocalDateTime) is null or i.createdAt <= :to)
            order by i.createdAt desc
            """)
    Page<Invoice> findSalesPage(
            @Param("companyId") Long companyId,
            @Param("salesChannel") SalesChannel salesChannel,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable);

    /** Same page, only with the sales of one creator ({@code creator} trimmed and in lower case; empty = none). */
    @Query("""
            select i from Invoice i
            where i.company.id = :companyId
              and i.salesChannel = :salesChannel
              and :creator <> '' and lower(trim(i.createdBy)) = :creator
              and (cast(:from as LocalDateTime) is null or i.createdAt >= :from)
              and (cast(:to as LocalDateTime) is null or i.createdAt <= :to)
            order by i.createdAt desc
            """)
    Page<Invoice> findSalesPageByCreator(
            @Param("companyId") Long companyId,
            @Param("salesChannel") SalesChannel salesChannel,
            @Param("creator") String creator,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable);

    @Query("""
            select count(i) from Invoice i
            where i.company.id = :companyId
              and i.salesChannel = :salesChannel
              and (cast(:from as LocalDateTime) is null or i.createdAt >= :from)
              and (cast(:to as LocalDateTime) is null or i.createdAt <= :to)
            """)
    long countSales(
            @Param("companyId") Long companyId,
            @Param("salesChannel") SalesChannel salesChannel,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    @Query("""
            select coalesce(sum(i.totalAmount), 0) from Invoice i
            where i.company.id = :companyId
              and i.salesChannel = :salesChannel
              and (cast(:from as LocalDateTime) is null or i.createdAt >= :from)
              and (cast(:to as LocalDateTime) is null or i.createdAt <= :to)
            """)
    BigDecimal sumSalesTotal(
            @Param("companyId") Long companyId,
            @Param("salesChannel") SalesChannel salesChannel,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    /** Same count, only with the sales of one creator ({@code creator} trimmed and in lower case; empty = none). */
    @Query("""
            select count(i) from Invoice i
            where i.company.id = :companyId
              and i.salesChannel = :salesChannel
              and :creator <> '' and lower(trim(i.createdBy)) = :creator
              and (cast(:from as LocalDateTime) is null or i.createdAt >= :from)
              and (cast(:to as LocalDateTime) is null or i.createdAt <= :to)
            """)
    long countSalesByCreator(
            @Param("companyId") Long companyId,
            @Param("salesChannel") SalesChannel salesChannel,
            @Param("creator") String creator,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    /** Same total, only with the sales of one creator ({@code creator} trimmed and in lower case; empty = none). */
    @Query("""
            select coalesce(sum(i.totalAmount), 0) from Invoice i
            where i.company.id = :companyId
              and i.salesChannel = :salesChannel
              and :creator <> '' and lower(trim(i.createdBy)) = :creator
              and (cast(:from as LocalDateTime) is null or i.createdAt >= :from)
              and (cast(:to as LocalDateTime) is null or i.createdAt <= :to)
            """)
    BigDecimal sumSalesTotalByCreator(
            @Param("companyId") Long companyId,
            @Param("salesChannel") SalesChannel salesChannel,
            @Param("creator") String creator,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    /**
     * Documents within a date range. Exists so the dashboard and the daily report do not
     * have to load <b>all</b> of the company's invoices just to look at one day.
     */
    List<Invoice> findByCompanyIdAndCreatedAtBetween(Long companyId, LocalDateTime from, LocalDateTime to);

    /**
     * Documents in the given statuses - use with {@code InvoiceStatus.collectableStatuses()}
     * so the question "what is left to collect?" is asked of the database.
     */
    List<Invoice> findByCompanyIdAndStatusIn(Long companyId, Collection<InvoiceStatus> statuses);

    /** Looks for an already stored invoice for the same contingency reference (offline idempotency). */
    java.util.Optional<Invoice> findByCompanyIdAndContingencyReference(Long companyId, String contingencyReference);

    /**
     * Total quantity sold per product for completed documents since a given date.
     * Used to calculate rotation speed (Daily Sales Velocity).
     */
    @Query("""
            select l.product.id, coalesce(sum(l.quantity), 0)
            from InvoiceLine l
            where l.invoice.company.id = :companyId
              and l.invoice.status in :statuses
              and l.invoice.createdAt >= :since
            group by l.product.id
            """)
    List<Object[]> sumQuantitySoldByProductSince(
            @Param("companyId") Long companyId,
            @Param("statuses") Collection<InvoiceStatus> statuses,
            @Param("since") LocalDateTime since);
}
