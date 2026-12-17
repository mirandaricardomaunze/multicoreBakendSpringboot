package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.dto.CreateProductCategoryRequest;
import mz.multicore.erp.modules.comercial.dto.CreateProductRequest;
import mz.multicore.erp.modules.comercial.service.ComercialService;
import mz.multicore.erp.modules.comercial.service.ProductCategoryService;
import mz.multicore.erp.modules.dataimport.dto.ImportCommitResultDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportPreviewDTO;
import mz.multicore.erp.modules.purchases.service.PurchaseService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/**
 * Preview and confirm the import of master data and opening balances (IMPORTACAO_DADOS_SPEC §3.1; balances, §5,
 * via {@link OpeningBalanceImportService}). Preview only
 * classifies. Confirm classifies the file again from scratch (it does not trust the preview), refuses on
 * any {@code ERRO} and saves the {@code NOVO}/{@code ASSOCIADO} rows in a single transaction, always through the
 * services that own each aggregate (§3.3): clients and products via commercial, suppliers via purchasing.
 */
@Service
public class DataImportService {

    private final ClientImportService clientImport;
    private final SupplierImportService supplierImport;
    private final ProductImportService productImport;
    private final ComercialService comercialService;
    private final ProductCategoryService categoryService;
    private final PurchaseService purchaseService;
    private final OpeningBalanceImportService openingBalances;
    private final AuditLogService auditLogService;

    public DataImportService(ClientImportService clientImport, SupplierImportService supplierImport,
                             ProductImportService productImport, ComercialService comercialService,
                             ProductCategoryService categoryService, PurchaseService purchaseService,
                             OpeningBalanceImportService openingBalances, AuditLogService auditLogService) {
        this.clientImport = clientImport;
        this.supplierImport = supplierImport;
        this.productImport = productImport;
        this.comercialService = comercialService;
        this.categoryService = categoryService;
        this.purchaseService = purchaseService;
        this.openingBalances = openingBalances;
        this.auditLogService = auditLogService;
    }

    /** §3.1 step 2: classifies each row without saving anything. */
    @Transactional(readOnly = true)
    public ImportPreviewDTO preview(String entityPath, byte[] content) {
        ImportEntity entity = ImportEntity.fromPath(entityPath);
        return switch (entity) {
            case CLIENTS -> clientImport.preview(content);
            case SUPPLIERS -> supplierImport.preview(content);
            case PRODUCTS -> productImport.preview(content);
            case OPENING_STOCK, OPENING_RECEIVABLES, OPENING_PAYABLES -> openingBalances.preview(entity, content);
        };
    }

    /**
     * §3.1 steps 3–4: all or nothing; a failure midway through writing undoes whatever was already saved. Each
     * saved confirmation leaves a single {@code DATA_IMPORT} entry in the audit trail, in the same transaction.
     */
    @Transactional
    public ImportCommitResultDTO commit(String entityPath, String fileName, byte[] content) {
        ImportEntity entity = ImportEntity.fromPath(entityPath);
        ImportPreviewDTO written = switch (entity) {
            case CLIENTS -> commitClients(content);
            case SUPPLIERS -> commitSuppliers(content);
            case PRODUCTS -> commitProducts(content);
            case OPENING_STOCK, OPENING_RECEIVABLES, OPENING_PAYABLES -> openingBalances.commit(entity, content);
        };
        ImportCommitResultDTO result = ImportCommitResultDTO.of(written);
        auditLogService.logCurrent(ImportAuditDetails.ACTION, ImportAuditDetails.describe(entity, fileName, result));
        return result;
    }

    /** {@code ASSOCIADO}: the manual registration links the shared client to the active company without changing its data. */
    private ImportPreviewDTO commitClients(byte[] content) {
        var plan = clientImport.plan(content).requireNoErrors();
        plan.toWrite().forEach(comercialService::createClient);
        return plan.preview();
    }

    private ImportPreviewDTO commitSuppliers(byte[] content) {
        var plan = supplierImport.plan(content).requireNoErrors();
        plan.toWrite().forEach(purchaseService::createSupplier);
        return plan.preview();
    }

    /** New categories are created first (§4.3) and the products that use them receive their id. */
    private ImportPreviewDTO commitProducts(byte[] content) {
        var plan = productImport.plan(content).requireNoErrors();
        Map<String, Long> createdCategories = new HashMap<>();
        for (String name : plan.categoriesToCreate()) {
            Long id = categoryService.create(
                    new CreateProductCategoryRequest(ImportCategoryPlan.codeFor(name), name, null)).id();
            createdCategories.put(ImportText.comparisonKey(name), id);
        }
        for (ProductImportService.ProductLine product : plan.toWrite()) {
            CreateProductRequest request = product.request().categoryId() != null
                    ? product.request()
                    : product.withCategory(createdCategories.get(ImportText.comparisonKey(product.category())));
            comercialService.createProduct(request);
        }
        return plan.preview();
    }
}
