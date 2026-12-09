package mz.multicore.erp.modules.purchases.repository;

import mz.multicore.erp.modules.purchases.model.Purchase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PurchaseRepository extends JpaRepository<Purchase, Long> {
    List<Purchase> findByCompanyId(Long companyId);

    boolean existsByCompanyId(Long companyId);

    /** Chave do Saldo Inicial Fornecedor: fornecedor + número original na empresa (IMPORTACAO_DADOS_SPEC §5.3). */
    boolean existsByCompanyIdAndSupplierIdAndOriginalNumber(Long companyId, Long supplierId, String originalNumber);

    /** A live (not cancelled) purchase already records this supplier invoice number. */
    boolean existsBySupplierIdAndSupplierInvoiceNumberIgnoreCaseAndStatusNot(Long supplierId, String number, String status);

    /** Payments, returns and refunds lock the purchase: concurrent ones cannot overpay or return more than bought. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from Purchase p where p.id = :id and p.company.id = :companyId")
    java.util.Optional<Purchase> lockByIdAndCompanyId(@org.springframework.data.repository.query.Param("id") Long id,
                                                      @org.springframework.data.repository.query.Param("companyId") Long companyId);
}
