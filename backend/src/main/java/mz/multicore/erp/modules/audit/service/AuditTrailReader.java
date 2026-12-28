package mz.multicore.erp.modules.audit.service;

import mz.multicore.erp.architecture.paging.PageQuery;
import mz.multicore.erp.architecture.paging.PageResponse;
import mz.multicore.erp.architecture.paging.PageResponseMapper;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.audit.dto.AuditLogDTO;
import mz.multicore.erp.modules.audit.model.AuditLog;
import mz.multicore.erp.modules.audit.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * What the current user may read of a company's audit trail (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §4.5, AR-06):
 * management reads everything except the refused requests, which only the administrator sees.
 */
@Service
@Transactional(readOnly = true)
public class AuditTrailReader {

    private static final String ADMIN_ONLY_ACTION = PermissionDenialRecorder.ACTION;

    private final AuditLogService auditLogService;
    private final AuditLogRepository auditLogRepository;

    public AuditTrailReader(AuditLogService auditLogService, AuditLogRepository auditLogRepository) {
        this.auditLogService = auditLogService;
        this.auditLogRepository = auditLogRepository;
    }

    public List<AuditLogDTO> list(Long companyId) {
        return visible(auditLogService.getLogsByCompany(companyId));
    }

    public List<AuditLogDTO> listMentioning(Long companyId, String reference) {
        return visible(auditLogService.getLogsMentioning(companyId, reference));
    }

    public PageResponse<AuditLogDTO> page(Long companyId, String text, Integer page, Integer size) {
        if (companyId == null || PermissionGuard.isAdmin()) {
            return auditLogService.getLogPage(companyId, text, page, size);
        }
        return PageResponseMapper.from(auditLogRepository.findPageWithoutAction(companyId,
                AuditLogService.searchText(text), ADMIN_ONLY_ACTION, PageQuery.of(page, size)), AuditLogService::toDto);
    }

    /** The refused requests alone, for the administrator. */
    public PageResponse<AuditLogDTO> pageOfPermissionDenials(Long companyId, String text, Integer page, Integer size) {
        PermissionGuard.requireAdmin("ver as recusas de permissão");
        if (companyId == null) {
            return PageResponse.single(List.of());
        }
        return PageResponseMapper.from(auditLogRepository.findPageOfAction(companyId,
                AuditLogService.searchText(text), ADMIN_ONLY_ACTION, PageQuery.of(page, size)), AuditLogService::toDto);
    }

    private static List<AuditLogDTO> visible(List<AuditLog> logs) {
        boolean admin = PermissionGuard.isAdmin();
        return logs.stream()
                .filter(log -> admin || !ADMIN_ONLY_ACTION.equals(log.getAction()))
                .map(AuditLogService::toDto)
                .toList();
    }
}
