package mz.multicore.erp.modules.numbering.repository;

import mz.multicore.erp.modules.numbering.model.DocumentSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DocumentSequenceRepository extends JpaRepository<DocumentSequence, Long> {

    /**
     * Reads the company/series/year counter with a pessimistic write lock, ensuring that
     * two concurrent transactions do not obtain the same number. Numbering is <b>per company</b>.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from DocumentSequence s where s.companyId = :companyId and s.series = :series and s.year = :year")
    Optional<DocumentSequence> lockByCompanyAndSeriesAndYear(@Param("companyId") Long companyId,
                                                             @Param("series") String series,
                                                             @Param("year") int year);
}
