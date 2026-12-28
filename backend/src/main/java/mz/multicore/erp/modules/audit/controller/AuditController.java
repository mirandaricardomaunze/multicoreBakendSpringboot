package mz.multicore.erp.modules.audit.controller;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.dto.AuditLogDTO;
import mz.multicore.erp.modules.audit.service.AuditTrailReader;
import mz.multicore.erp.architecture.paging.PageResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Audit records of the active company. Scoped by the context's company (SecurityInterceptor). */
@RestController
@RequestMapping("/api/audit")
public class AuditController {

    private final AuditTrailReader auditTrailReader;

    public AuditController(AuditTrailReader auditTrailReader) {
        this.auditTrailReader = auditTrailReader;
    }

    @GetMapping("/logs")
    public List<AuditLogDTO> logs() {
        return auditTrailReader.list(CurrentUserContext.getCurrentCompanyId());
    }

    /** History of one record of the active company, by the reference its events quote (e.g. FT-2026/2). */
    @GetMapping("/logs/reference")
    public List<AuditLogDTO> logsByReference(@RequestParam("ref") String reference) {
        return auditTrailReader.listMentioning(CurrentUserContext.getCurrentCompanyId(), reference);
    }

    /** The trail a page at a time (50 by default, at most 200), with a search over the whole history. */
    @GetMapping("/logs/page")
    public PageResponse<AuditLogDTO> page(@RequestParam(required = false) Integer page,
                                          @RequestParam(required = false) Integer size,
                                          @RequestParam(required = false) String q) {
        return auditTrailReader.page(CurrentUserContext.getCurrentCompanyId(), q, page, size);
    }

    /** The requests refused for lack of permission, paged and searched like the trail; administrator only. */
    @GetMapping("/permission-denials")
    public PageResponse<AuditLogDTO> permissionDenials(@RequestParam(required = false) Integer page,
                                                       @RequestParam(required = false) Integer size,
                                                       @RequestParam(required = false) String q) {
        return auditTrailReader.pageOfPermissionDenials(CurrentUserContext.getCurrentCompanyId(), q, page, size);
    }
}
