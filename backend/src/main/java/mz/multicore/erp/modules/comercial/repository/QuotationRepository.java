package mz.multicore.erp.modules.comercial.repository;

import mz.multicore.erp.modules.comercial.model.Quotation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface QuotationRepository extends JpaRepository<Quotation, Long> {

    List<Quotation> findByCompanyIdOrderByQuotationDateDesc(Long companyId);

    /**
     * Loads the quotation with its lines, ensuring company scope. It is the <b>only</b> loader
     * used by the service's actions - whoever has no access to the company does not find the document, instead
     * of finding it and being refused afterwards.
     */
    @Query("select distinct q from Quotation q left join fetch q.lines "
            + "where q.id = :id and q.company.id = :companyId")
    Optional<Quotation> findByIdWithLinesAndCompanyId(@Param("id") Long id,
                                                       @Param("companyId") Long companyId);

    @Query("select distinct q from Quotation q left join fetch q.lines "
            + "where q.company.id = :companyId and q.status in (mz.multicore.erp.modules.comercial.model.QuotationStatus.DRAFT, "
            + "mz.multicore.erp.modules.comercial.model.QuotationStatus.SENT, "
            + "mz.multicore.erp.modules.comercial.model.QuotationStatus.ACCEPTED) "
            + "order by q.quotationDate desc")
    List<Quotation> findOpenByCompanyIdWithLines(@Param("companyId") Long companyId);

    Optional<Quotation> findByIdAndCompanyId(Long id, Long companyId);
}
