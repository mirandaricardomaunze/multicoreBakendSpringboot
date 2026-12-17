package mz.multicore.erp.modules.purchases.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.purchases.model.Purchase;
import mz.multicore.erp.modules.purchases.model.PurchaseOrder;
import mz.multicore.erp.modules.purchases.model.Supplier;
import mz.multicore.erp.modules.purchases.model.SupplierReturn;
import mz.multicore.erp.modules.purchases.repository.PurchaseOrderRepository;
import mz.multicore.erp.modules.purchases.repository.PurchaseRepository;
import mz.multicore.erp.modules.purchases.repository.SupplierRepository;
import mz.multicore.erp.modules.purchases.repository.SupplierReturnRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Read port for purchases suppliers, for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 * Direct purchases and supplier orders, rarely read outside purchases, live here because they belong to the
 * closest aggregate. Foreign writes go through {@link SupplierCommandService}. The returned entities
 * are only for JPA relations inside the backend and never leave to a Controller.
 */
@Service
@Transactional(readOnly = true)
public class SupplierLookup {

    static final String NOT_FOUND = "Fornecedor não encontrado.";

    private final SupplierRepository supplierRepository;
    private final PurchaseRepository purchaseRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierReturnRepository supplierReturnRepository;

    public SupplierLookup(SupplierRepository supplierRepository,
                          PurchaseRepository purchaseRepository,
                          PurchaseOrderRepository purchaseOrderRepository,
                          SupplierReturnRepository supplierReturnRepository) {
        this.supplierRepository = supplierRepository;
        this.purchaseRepository = purchaseRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.supplierReturnRepository = supplierReturnRepository;
    }

    /** Supplier by id; {@code BusinessRuleException("Fornecedor não encontrado.")} if it does not exist. */
    public Supplier require(Long id) {
        return find(id).orElseThrow(() -> new BusinessRuleException(NOT_FOUND));
    }

    public Optional<Supplier> find(Long id) {
        return id == null ? Optional.empty() : supplierRepository.findById(id);
    }

    /** All suppliers of the company (active and inactive). */
    public List<Supplier> listForCompany(Long companyId) {
        return supplierRepository.findByCompanyId(companyId);
    }

    /** Whether a supplier with this NUIT exists in the company (active or inactive). */
    public boolean existsForCompanyByTaxId(String taxId, Long companyId) {
        return taxId != null && companyId != null && supplierRepository.existsByTaxIdAndCompanyId(taxId, companyId);
    }

    /** Company supplier by NUIT (active or inactive). */
    public Optional<Supplier> findForCompanyByTaxId(String taxId, Long companyId) {
        return taxId == null || companyId == null
                ? Optional.empty()
                : supplierRepository.findFirstByTaxIdAndCompanyId(taxId, companyId);
    }

    /** Supplier by id, only if it belongs to the company; {@code BusinessRuleException("Fornecedor não encontrado.")} otherwise. */
    public Supplier requireForCompany(Long id, Long companyId) {
        return (id == null || companyId == null
                ? Optional.<Supplier>empty()
                : supplierRepository.findByIdAndCompanyId(id, companyId))
                .orElseThrow(() -> new BusinessRuleException(NOT_FOUND));
    }

    /** A Supplier Opening Balance already exists for this supplier with this original number in the company (§5.3). */
    public boolean existsOpeningPayable(Long companyId, Long supplierId, String originalNumber) {
        return originalNumber != null
                && purchaseRepository.existsByCompanyIdAndSupplierIdAndOriginalNumber(
                        companyId, supplierId, originalNumber);
    }

    /** Active suppliers of the company. */
    public List<Supplier> listActiveForCompany(Long companyId) {
        return supplierRepository.findByCompanyIdAndActiveTrue(companyId);
    }

    /** Direct purchases of the company. */
    public List<Purchase> listPurchasesForCompany(Long companyId) {
        return purchaseRepository.findByCompanyId(companyId);
    }

    /** Direct purchases of all companies (platform view, no active company). */
    public List<Purchase> listAllPurchases() {
        return purchaseRepository.findAll();
    }

    /** Supplier orders of the company, from most recent to oldest. */
    public List<PurchaseOrder> listPurchaseOrdersForCompany(Long companyId) {
        return purchaseOrderRepository.findByCompanyIdOrderByOrderDateDesc(companyId);
    }

    /** Supplier returns of the company, from most recent to oldest. */
    public List<SupplierReturn> listSupplierReturnsForCompany(Long companyId) {
        return supplierReturnRepository.findByCompanyIdOrderByReturnDateDesc(companyId);
    }
}
