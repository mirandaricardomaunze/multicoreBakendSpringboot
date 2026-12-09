package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.inventory.dto.CreateInventorySessionRequest;
import mz.multicore.erp.modules.inventory.dto.InventoryClosePreviewDTO;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;
import mz.multicore.erp.modules.inventory.dto.InventoryStatus;
import mz.multicore.erp.modules.inventory.dto.UpdateInventoryItemCountRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Orquestrador tenant-scoped de sessões de inventário físico e contagem de stock. */
@Service
public class InventoryPhysicalCountingService {

    private final InventoryCountingLifecycleService lifecycleService;
    private final InventoryCountingQueryService queryService;

    @Autowired
    public InventoryPhysicalCountingService(InventoryCountingLifecycleService lifecycleService,
                                            InventoryCountingQueryService queryService) {
        this.lifecycleService = lifecycleService;
        this.queryService = queryService;
    }

    @Transactional
    public InventorySessionDTO createSession(CreateInventorySessionRequest request, Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        PermissionGuard.requireManagerOrAdmin("abrir um inventário");
        return lifecycleService.createSession(request, companyId);
    }

    @Transactional
    public InventorySessionDTO startCounting(Long sessionId, Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        PermissionGuard.requireManagerOrAdmin("iniciar a contagem");
        return lifecycleService.startCounting(sessionId, companyId);
    }

    @Transactional
    public InventorySessionDTO recordCount(Long sessionId, UpdateInventoryItemCountRequest request, Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        return lifecycleService.recordCount(sessionId, request, companyId);
    }

    @Transactional
    public InventorySessionDTO closeAndAdjustStock(Long sessionId, Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        PermissionGuard.requireManagerOrAdmin("fechar e acertar o inventário");
        return lifecycleService.closeAndAdjustStock(sessionId, companyId);
    }

    @Transactional(readOnly = true)
    public InventoryClosePreviewDTO closePreview(Long sessionId, Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        PermissionGuard.requireManagerOrAdmin("ver o resumo do fecho");
        return lifecycleService.closePreview(sessionId, companyId);
    }

    @Transactional
    public InventorySessionDTO cancelSession(Long sessionId, Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        PermissionGuard.requireManagerOrAdmin("cancelar o inventário");
        return lifecycleService.cancelSession(sessionId, companyId);
    }

    @Transactional(readOnly = true)
    public InventorySessionDTO getSessionById(Long sessionId, Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        InventorySessionDTO session = queryService.getSessionById(sessionId, companyId);
        if (!PermissionGuard.isManagerOrAdmin() && !InventoryCountingVisibility.counterSees(session)) {
            throw new BusinessRuleException("Sessão de inventário não encontrada.");
        }
        return session;
    }

    @Transactional(readOnly = true)
    public List<InventorySessionDTO> listSessions(Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        boolean manager = PermissionGuard.isManagerOrAdmin();
        return queryService.listSessions(companyId).stream()
                .filter(s -> manager || InventoryCountingVisibility.counterSees(s)).toList();
    }
}
