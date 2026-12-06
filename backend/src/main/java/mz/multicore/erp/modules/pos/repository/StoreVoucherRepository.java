package mz.multicore.erp.modules.pos.repository;

import mz.multicore.erp.modules.pos.model.StoreVoucher;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StoreVoucherRepository extends JpaRepository<StoreVoucher, Long> {
    Optional<StoreVoucher> findByCodeAndCompanyId(String code, Long companyId);

    /** Redemption locks the voucher row: two tills redeeming the same code at once cannot both spend the balance. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from StoreVoucher v where v.code = :code and v.company.id = :companyId")
    Optional<StoreVoucher> lockByCodeAndCompanyId(@Param("code") String code, @Param("companyId") Long companyId);
    Optional<StoreVoucher> findByCode(String code);
    List<StoreVoucher> findByCompanyIdOrderByIssuedAtDesc(Long companyId);
    List<StoreVoucher> findByClientIdAndCompanyIdOrderByIssuedAtDesc(Long clientId, Long companyId);
    Optional<StoreVoucher> findByCreditNoteId(Long creditNoteId);
    boolean existsByCode(String code);
}
