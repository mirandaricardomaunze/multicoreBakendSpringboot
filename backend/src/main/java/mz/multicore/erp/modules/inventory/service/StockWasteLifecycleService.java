package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.architecture.security.SegregationOfDuties;
import mz.multicore.erp.modules.approvals.service.ApprovalService;
import mz.multicore.erp.modules.audit.service.AuditTrail;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.service.ProductLookup;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.inventory.dto.ApproveWasteRequest;
import mz.multicore.erp.modules.inventory.dto.CreateStockWasteRequest;
import mz.multicore.erp.modules.inventory.dto.StockWasteDTO;
import mz.multicore.erp.modules.inventory.model.ProductBatch;
import mz.multicore.erp.modules.inventory.model.StockMovement;
import mz.multicore.erp.modules.inventory.model.StockWaste;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.model.WasteReason;
import mz.multicore.erp.modules.inventory.model.WasteStatus;
import mz.multicore.erp.modules.inventory.repository.ProductBatchRepository;
import mz.multicore.erp.modules.inventory.repository.StockWasteRepository;
import mz.multicore.erp.modules.inventory.repository.WarehouseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Lifecycle management, idempotent registration and approval decision for stock breakages.
 */
@Service
public class StockWasteLifecycleService {

    public static final BigDecimal APPROVAL_THRESHOLD = new BigDecimal("2500.00");

    private final StockWasteRepository wasteRepository;
    private final ProductLookup productLookup;
    private final WarehouseRepository warehouseRepository;
    private final ProductBatchRepository batchRepository;
    private final InventoryService inventoryService;
    private final CompanyLookup companyLookup;
    private final AuditTrail auditTrail;
    private final ApprovalService approvalService;

    public StockWasteLifecycleService(
            StockWasteRepository wasteRepository,
            ProductLookup productLookup,
            WarehouseRepository warehouseRepository,
            ProductBatchRepository batchRepository,
            InventoryService inventoryService,
            CompanyLookup companyLookup,
            AuditTrail auditTrail,
            ApprovalService approvalService
    ) {
        this.wasteRepository = wasteRepository;
        this.productLookup = productLookup;
        this.warehouseRepository = warehouseRepository;
        this.batchRepository = batchRepository;
        this.inventoryService = inventoryService;
        this.companyLookup = companyLookup;
        this.auditTrail = auditTrail;
        this.approvalService = approvalService;
    }

    @Transactional
    public StockWasteDTO registerWaste(CreateStockWasteRequest req) {
        if (req == null) {
            throw new BusinessRuleException("Dados de registo de quebra não fornecidos.");
        }
        if (req.companyId() == null) {
            throw new BusinessRuleException("Empresa é obrigatória.");
        }
        if (req.warehouseId() == null) {
            throw new BusinessRuleException("Armazém é obrigatório.");
        }
        if (req.productId() == null) {
            throw new BusinessRuleException("Produto é obrigatório.");
        }
        if (req.quantity() == null || req.quantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleException("A quantidade de quebra deve ser maior que zero.");
        }
        if (req.reason() == null) {
            throw new BusinessRuleException("O motivo da quebra é obrigatório.");
        }

        CurrentUserContext.requireCompany(req.companyId());
        String key = req.idempotencyKey();
        String fingerprint = key == null ? null : wasteFingerprint(req);
        if (key != null) {
            Optional<StockWaste> previous = wasteRepository.findByCompanyIdAndIdempotencyKey(req.companyId(), key);
            if (previous.isPresent()) {
                if (!fingerprint.equals(previous.get().getRequestFingerprint())) {
                    throw new BusinessRuleException(
                            "A chave de idempotência desta quebra já foi usada com dados diferentes.");
                }
                return StockWasteQueryService.toDTO(previous.get());
            }
        }

        Company company = companyLookup.require(req.companyId());
        Warehouse warehouse = warehouseRepository.findById(req.warehouseId())
                .orElseThrow(() -> new BusinessRuleException("Armazém não encontrado: " + req.warehouseId()));
        if (warehouse.getCompany() == null || !req.companyId().equals(warehouse.getCompany().getId())) {
            throw new BusinessRuleException("O armazém não pertence à empresa activa.");
        }
        Product product = productLookup.requireForCompany(req.productId(), req.companyId());

        ProductBatch batch = null;
        if (req.batchId() != null) {
            batch = batchRepository.findById(req.batchId())
                    .orElseThrow(() -> new BusinessRuleException("Lote não encontrado: " + req.batchId()));
            if (!batch.getProduct().getId().equals(product.getId())) {
                throw new BusinessRuleException("O lote seleccionado não pertence ao produto indicado.");
            }
            if (batch.getWarehouse() == null || !warehouse.getId().equals(batch.getWarehouse().getId())) {
                throw new BusinessRuleException("O lote seleccionado não pertence ao armazém indicado.");
            }
        }

        BigDecimal unitCost = resolveUnitCost(product);
        BigDecimal totalCost = unitCost.multiply(req.quantity()).setScale(2, RoundingMode.HALF_UP);

        String username = CurrentUserContext.getUsername();

        StockWaste waste = new StockWaste();
        waste.setCompany(company);
        waste.setWarehouse(warehouse);
        waste.setProduct(product);
        waste.setBatch(batch);
        waste.setQuantity(req.quantity());
        waste.setUnitCost(unitCost);
        waste.setTotalCost(totalCost);
        waste.setReason(req.reason());
        waste.setNotes(req.notes());
        waste.setIdempotencyKey(key);
        waste.setRequestFingerprint(fingerprint);
        waste.setRegisteredBy(username != null && !username.isBlank() ? username : "SISTEMA");

        // A manager's waste above the threshold waits for someone else (PERMISSOES_PROFISSIONAIS_SPEC §3.5).
        if (totalCost.compareTo(APPROVAL_THRESHOLD) <= 0 || PermissionGuard.isAdmin()) {
            waste.setStatus(WasteStatus.APPROVED);
            waste.setApprovedBy(waste.getRegisteredBy());
            waste.setApprovedAt(LocalDateTime.now());
        } else {
            waste.setStatus(WasteStatus.PENDING_APPROVAL);
        }

        StockWaste saved = key == null ? waste : wasteRepository.saveAndFlush(waste);
        if (waste.getStatus() == WasteStatus.APPROVED) {
            StockMovement movement = deductStockForWaste(product, warehouse, batch, req.quantity(), req.reason());
            saved.setStockMovement(movement);
        }
        saved = wasteRepository.save(saved);
        if (saved.getStatus() == WasteStatus.PENDING_APPROVAL && approvalService != null) {
            approvalService.submitRequest(
                    "STOCK_WASTE",
                    saved.getId(),
                    saved.getTotalCost(),
                    "Quebra de stock #" + saved.getId() + " - " + product.getName() + " (" + req.reason() + ")",
                    "MANAGER",
                    false
            );
        }
        if (auditTrail != null) {
            auditTrail.logEvent(saved.getRegisteredBy(), company.getId(), "STOCK_WASTE_REGISTER",
                    "Registo de quebra de stock #" + saved.getId() + " (" + product.getSku() + " - " + product.getName()
                            + "): quantidade=" + DisplayNumbers.qty(req.quantity()) + ", total=" + DisplayNumbers.money(totalCost) + " MT, motivo=" + req.reason()
                            + ", estado=" + saved.getStatus());
        }
        return StockWasteQueryService.toDTO(saved);
    }

    @Transactional
    public StockWasteDTO approveWaste(Long id, ApproveWasteRequest req) {
        StockWaste waste = wasteRepository.findByIdAndCompanyId(id, CurrentUserContext.requireCurrentCompanyId())
                .orElseThrow(() -> new BusinessRuleException("Registo de quebra não encontrado: " + id));

        if (waste.getStatus() != WasteStatus.PENDING_APPROVAL) {
            throw new BusinessRuleException("Este registo já foi processado (estado actual: " + waste.getStatus() + ").");
        }
        SegregationOfDuties.requireMayApprove(waste, CurrentUserContext.getCurrentUser());

        String approver = CurrentUserContext.getUsername();
        if (approver == null || approver.isBlank()) {
            approver = "GESTOR";
        }

        waste.setApprovedBy(approver);
        waste.setApprovedAt(LocalDateTime.now());
        if (req != null && req.approved()) {
            waste.setStatus(WasteStatus.APPROVED);

            if (req.notes() != null && !req.notes().isBlank()) {
                String existing = waste.getNotes() != null ? waste.getNotes() + " | " : "";
                waste.setNotes(existing + "Aprovado: " + req.notes());
            }

            StockMovement movement = deductStockForWaste(
                    waste.getProduct(), waste.getWarehouse(), waste.getBatch(), waste.getQuantity(), waste.getReason());
            waste.setStockMovement(movement);
        } else {
            waste.setStatus(WasteStatus.REJECTED);

            if (req != null && req.notes() != null && !req.notes().isBlank()) {
                String existing = waste.getNotes() != null ? waste.getNotes() + " | " : "";
                waste.setNotes(existing + "Rejeitado: " + req.notes());
            }
        }

        StockWaste saved = wasteRepository.save(waste);
        if (approvalService != null) {
            approvalService.cancelPendingForDocument("STOCK_WASTE", id, "Decidido directamente na gestão de quebras.");
        }
        if (auditTrail != null) {
            String subject = "Quebra de stock #" + saved.getId() + " (" + saved.getProduct().getSku() + ")";
            String figures = ", quantidade=" + DisplayNumbers.qty(saved.getQuantity())
                    + ", valor=" + DisplayNumbers.money(saved.getTotalCost()) + " MT";
            if (saved.getStatus() == WasteStatus.APPROVED) {
                auditTrail.recordApproval("STOCK_WASTE_APPROVE", subject + " aprovada" + figures, saved);
            } else {
                auditTrail.logEvent(approver, saved.getCompany().getId(), "STOCK_WASTE_REJECT",
                        subject + " rejeitada por " + approver + figures);
            }
        }
        return StockWasteQueryService.toDTO(saved);
    }

    private StockMovement deductStockForWaste(
            Product product, Warehouse warehouse, ProductBatch batch, BigDecimal quantity, WasteReason reason) {
        String batchNumber = batch != null ? batch.getBatchNumber() : null;
        LocalDate expirationDate = batch != null ? batch.getExpirationDate() : null;

        return inventoryService.registerMovement(
                product,
                warehouse,
                quantity.negate(),
                "WASTE",
                batchNumber,
                null,
                "Quebra de Stock (" + reason.getDescription() + ")",
                expirationDate
        );
    }

    public static BigDecimal resolveUnitCost(Product product) {
        if (product.getPurchasePrice() != null && product.getPurchasePrice().compareTo(BigDecimal.ZERO) > 0) {
            return product.getPurchasePrice();
        }
        if (product.getUnitPrice() != null && product.getUnitPrice().compareTo(BigDecimal.ZERO) > 0) {
            return product.getUnitPrice();
        }
        return BigDecimal.ZERO;
    }

    private static String wasteFingerprint(CreateStockWasteRequest request) {
        StringBuilder canonical = new StringBuilder(192);
        appendFingerprintPart(canonical, request.companyId());
        appendFingerprintPart(canonical, request.warehouseId());
        appendFingerprintPart(canonical, request.productId());
        appendFingerprintPart(canonical, request.batchId());
        appendFingerprintPart(canonical, request.quantity().stripTrailingZeros().toPlainString());
        appendFingerprintPart(canonical, request.reason());
        appendFingerprintPart(canonical, request.notes());
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(canonical.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 indisponível no runtime Java.", impossible);
        }
    }

    private static void appendFingerprintPart(StringBuilder target, Object value) {
        String text = value == null ? "<null>" : value.toString().trim();
        target.append(text.length()).append(':').append(text).append('|');
    }
}
