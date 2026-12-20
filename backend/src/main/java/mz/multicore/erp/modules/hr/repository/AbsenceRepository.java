package mz.multicore.erp.modules.hr.repository;

import mz.multicore.erp.modules.hr.model.Absence;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface AbsenceRepository extends JpaRepository<Absence, Long> {

    @Query("SELECT a FROM Absence a JOIN FETCH a.employee e WHERE e.company.id = :companyId ORDER BY a.startDate DESC, a.id DESC")
    List<Absence> findAllWithEmployeeByCompanyId(@Param("companyId") Long companyId);

    /**
     * <b>Unpaid</b> absences of an employee that overlap a period.
     *
     * <p>The types come from {@code AbsencePayRule} instead of being written here: the rule of which
     * absences are deducted is a business decision, and burying it in a literal in this query
     * meant any new type would be paid without anyone having decided so (§B8.5).
     */
    @Query("SELECT a FROM Absence a WHERE a.employee.id = :employeeId AND a.absenceType IN :unpaidTypes "
            + "AND a.startDate <= :periodEnd AND a.endDate >= :periodStart")
    List<Absence> findUnpaidOverlapping(@Param("employeeId") Long employeeId,
                                        @Param("periodStart") LocalDate periodStart,
                                        @Param("periodEnd") LocalDate periodEnd,
                                        @Param("unpaidTypes") java.util.Collection<String> unpaidTypes);

    /** Absence of the active company, with the employee loaded; the deletion audit needs the name. */
    @Query("SELECT a FROM Absence a JOIN FETCH a.employee e WHERE a.id = :id AND e.company.id = :companyId")
    Optional<Absence> findByIdAndEmployeeCompanyId(@Param("id") Long id, @Param("companyId") Long companyId);

    /** An absence already exists on that day; makes automatic generation by the time sheet close idempotent. */
    boolean existsByEmployeeIdAndStartDate(Long employeeId, LocalDate startDate);

    boolean existsByIdAndEmployeeCompanyId(Long id, Long companyId);

    void deleteByIdAndEmployeeCompanyId(Long id, Long companyId);
}
