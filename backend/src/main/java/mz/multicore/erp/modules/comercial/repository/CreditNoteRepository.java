package mz.multicore.erp.modules.comercial.repository;

import mz.multicore.erp.modules.comercial.model.CreditNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface CreditNoteRepository extends JpaRepository<CreditNote, Long> {

    /**
     * Sums the quantities already returned for an {@code InvoiceLine}, ignoring rejected
     * or cancelled notes. Used to validate that a new credit note does not exceed what
     * was sold on that line.
     */
    @Query("SELECT COALESCE(SUM(l.quantity), 0) FROM CreditNoteLine l " +
            "WHERE l.invoiceLine.id = :invoiceLineId " +
            "AND l.creditNote.status <> mz.multicore.erp.modules.comercial.model.NoteStatus.REJECTED " +
            "AND l.creditNote.status <> mz.multicore.erp.modules.comercial.model.NoteStatus.CANCELLED")
    BigDecimal sumNonVoidedReturnedByInvoiceLineId(@Param("invoiceLineId") Long invoiceLineId);

    @Query("SELECT n FROM CreditNote n " +
            "JOIN FETCH n.client JOIN FETCH n.invoice " +
            "LEFT JOIN FETCH n.warehouse " +
            "WHERE n.company.id = :companyId " +
            "ORDER BY n.issueDate DESC")
    List<CreditNote> findByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT n FROM CreditNote n " +
            "JOIN FETCH n.client JOIN FETCH n.invoice JOIN FETCH n.company " +
            "LEFT JOIN FETCH n.warehouse " +
            "LEFT JOIN FETCH n.lines l LEFT JOIN FETCH l.product " +
            "WHERE n.id = :id")
    Optional<CreditNote> findByIdWithLines(@Param("id") Long id);

    @Query("SELECT n FROM CreditNote n JOIN FETCH n.client JOIN FETCH n.invoice JOIN FETCH n.company " +
            "LEFT JOIN FETCH n.warehouse LEFT JOIN FETCH n.lines l LEFT JOIN FETCH l.product " +
            "WHERE n.id = :id AND n.company.id = :companyId")
    Optional<CreditNote> findByIdWithLinesAndCompanyId(@Param("id") Long id, @Param("companyId") Long companyId);

    Optional<CreditNote> findByInvoiceIdAndPosReturnIdempotencyKey(Long invoiceId, String posReturnIdempotencyKey);

    long countByCompanyId(Long companyId);

    @Query("SELECT n.invoice.id FROM CreditNote n WHERE n.id = :id AND n.company.id = :companyId")
    Optional<Long> findInvoiceIdByIdAndCompanyId(@Param("id") Long id, @Param("companyId") Long companyId);
}
