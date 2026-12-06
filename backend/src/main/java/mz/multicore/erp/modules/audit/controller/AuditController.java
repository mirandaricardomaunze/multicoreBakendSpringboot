package mz.multicore.erp.modules.audit.controller;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.dto.AuditLogDTO;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.architecture.paging.PageResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Registos de auditoria da empresa activa. Escopo pela empresa do contexto (SecurityInterceptor). */
@RestController
@RequestMapping("/api/audit")
public class AuditController {

    private final AuditLogService auditLogService;

    public AuditController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @GetMapping("/logs")
    public List<AuditLogDTO> logs() {
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        return auditLogService.getLogsByCompany(companyId).stream()
                .map(AuditLogService::toDto)
                .toList();
    }

    /** History of one record of the active company, by the reference its events quote (e.g. FT-2026/2). */
    @GetMapping("/logs/reference")
    public List<AuditLogDTO> logsByReference(@RequestParam("ref") String reference) {
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        return auditLogService.getLogsMentioning(companyId, reference).stream()
                .map(AuditLogService::toDto)
                .toList();
    }

    /** The trail a page at a time (50 by default, at most 200), with a search over the whole history. */
    @GetMapping("/logs/page")
    public PageResponse<AuditLogDTO> page(@RequestParam(required = false) Integer page,
                                          @RequestParam(required = false) Integer size,
                                          @RequestParam(required = false) String q) {
        return auditLogService.getLogPage(CurrentUserContext.getCurrentCompanyId(), q, page, size);
    }
}
