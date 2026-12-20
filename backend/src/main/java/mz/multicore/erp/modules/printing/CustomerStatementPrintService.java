package mz.multicore.erp.modules.printing;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.comercial.dto.CustomerStatementDTO;
import mz.multicore.erp.modules.comercial.service.CustomerStatementService;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyService;
import mz.multicore.erp.modules.documents.dto.DocumentTemplateDTO;
import mz.multicore.erp.modules.documents.model.DocumentType;
import mz.multicore.erp.modules.documents.service.DocumentConfigService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** Facade for issuing the Canonical Customer Current Account Statement as an A4 PDF, using the company template (§3.5). */
@Service
public class CustomerStatementPrintService {

    private final CustomerStatementService statementService;
    private final CompanyService companyService;
    private final DocumentConfigService documentConfigService;
    private final CustomerStatementDocumentRenderer documentRenderer;

    @Autowired
    public CustomerStatementPrintService(CustomerStatementService statementService,
                                         CompanyService companyService,
                                         DocumentConfigService documentConfigService,
                                         CustomerStatementDocumentRenderer documentRenderer) {
        this.statementService = statementService;
        this.companyService = companyService;
        this.documentConfigService = documentConfigService;
        this.documentRenderer = documentRenderer;
    }

    /** Backward-compatible constructor kept for existing tests and integrations. */
    public CustomerStatementPrintService(CustomerStatementService statementService,
                                         CompanyService companyService,
                                         DocumentConfigService documentConfigService) {
        this(statementService, companyService, documentConfigService, new CustomerStatementDocumentRenderer());
    }

    @Transactional(readOnly = true)
    public byte[] render(Long companyId, Long clientId, LocalDate startDate, LocalDate endDate) {
        Company company = companyService.getCompanyById(companyId);
        if (company == null) {
            throw new BusinessRuleException("Empresa não encontrada: " + companyId);
        }
        CustomerStatementDTO statement = statementService.getStatement(clientId, startDate, endDate);
        DocumentTemplateDTO template = documentConfigService.getTemplate(companyId, DocumentType.COMMERCIAL);
        return documentRenderer.render(company, statement, template);
    }
}
