package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.hr.dto.EmployeeDocumentDTO;
import mz.multicore.erp.modules.hr.dto.SaveEmployeeDocumentRequest;
import mz.multicore.erp.modules.hr.model.Employee;
import mz.multicore.erp.modules.hr.model.EmployeeDocument;
import mz.multicore.erp.modules.hr.repository.EmployeeDocumentRepository;
import mz.multicore.erp.modules.hr.repository.EmployeeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Employee documents with an expiry date. See docs/RH_COMPLETO_SPEC.md §B8.8.
 *
 * <p><b>A foreign worker's DIRE expiring without warning means a fine</b>, and that date did not
 * exist anywhere in the system. This is not a digital archive (it stores no files): it is what
 * makes the <b>date</b> known, which is the part that costs money when it fails.
 */
@Service
public class EmployeeDocumentService {

    /** Lead time with which an expiring document starts to be flagged. */
    public static final int EXPIRY_ALERT_DAYS = 45;

    private final EmployeeDocumentRepository documentRepository;
    private final EmployeeRepository employeeRepository;
    private final CompanyLookup companyLookup;
    private final AuditLogService auditLogService;

    public EmployeeDocumentService(EmployeeDocumentRepository documentRepository,
                                   EmployeeRepository employeeRepository,
                                   CompanyLookup companyLookup,
                                   AuditLogService auditLogService) {
        this.documentRepository = documentRepository;
        this.employeeRepository = employeeRepository;
        this.companyLookup = companyLookup;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<EmployeeDocumentDTO> list() {
        return documentRepository.findAllByCompany(currentCompanyId()).stream()
                .map(EmployeeDocumentService::toDTO).toList();
    }

    @Transactional(readOnly = true)
    public List<EmployeeDocumentDTO> listForEmployee(Long employeeId) {
        return documentRepository.findByEmployee(employeeId, currentCompanyId()).stream()
                .map(EmployeeDocumentService::toDTO).toList();
    }

    /** Those expiring in the next {@value #EXPIRY_ALERT_DAYS} days <b>and those already expired</b>. */
    @Transactional(readOnly = true)
    public List<EmployeeDocumentDTO> expiringSoon() {
        return documentRepository
                .findExpiringUntil(currentCompanyId(), LocalDate.now().plusDays(EXPIRY_ALERT_DAYS))
                .stream().map(EmployeeDocumentService::toDTO).toList();
    }

    @Transactional
    public EmployeeDocumentDTO save(SaveEmployeeDocumentRequest request) {
        PermissionGuard.requireManagerOrAdmin("gerir documentos de colaboradores");
        Employee employee = employeeRepository
                .findByIdAndCompanyId(request.employeeId(), currentCompanyId())
                .orElseThrow(() -> new BusinessRuleException("Colaborador não encontrado na empresa activa."));
        if (request.expiryDate() != null && request.issueDate() != null
                && request.expiryDate().isBefore(request.issueDate())) {
            throw new BusinessRuleException("A validade não pode ser anterior à emissão.");
        }

        EmployeeDocument document = new EmployeeDocument();
        document.setCompany(companyLookup.requireActive(currentCompanyId()));
        document.setEmployee(employee);
        document.setDocumentType(request.documentType().trim().toUpperCase());
        document.setDocumentNumber(blankToNull(request.documentNumber()));
        document.setIssueDate(request.issueDate());
        document.setExpiryDate(request.expiryDate());
        document.setNotes(blankToNull(request.notes()));

        EmployeeDocument saved = documentRepository.save(document);
        auditLogService.logCurrent("EMPLOYEE_DOCUMENT_SAVE", String.format(
                "Documento %s de %s registado%s",
                saved.getDocumentType(), employee.getName(),
                saved.getExpiryDate() == null ? " (não caduca)" : ", válido até " + saved.getExpiryDate()));
        return toDTO(saved);
    }

    @Transactional
    public void delete(Long id) {
        PermissionGuard.requireManagerOrAdmin("gerir documentos de colaboradores");
        EmployeeDocument document = documentRepository.findByIdAndCompanyId(id, currentCompanyId())
                .orElseThrow(() -> new BusinessRuleException("Documento não encontrado."));
        String detail = String.format("Documento %s de %s eliminado",
                document.getDocumentType(), document.getEmployee().getName());
        documentRepository.delete(document);
        auditLogService.logCurrent("EMPLOYEE_DOCUMENT_DELETE", detail);
    }

    private Long currentCompanyId() {
        return CurrentUserContext.requireCurrentCompanyId();
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static EmployeeDocumentDTO toDTO(EmployeeDocument d) {
        LocalDate today = LocalDate.now();
        return new EmployeeDocumentDTO(d.getId(), d.getEmployee().getId(), d.getEmployee().getName(),
                d.getDocumentType(), d.getDocumentNumber(), d.getIssueDate(), d.getExpiryDate(),
                d.daysUntilExpiry(today), d.isExpired(today), d.getNotes());
    }
}
