package mz.multicore.erp.modules.printing;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.comercial.dto.DebtCollectionNoticeDTO;
import mz.multicore.erp.modules.comercial.service.CreditRiskService;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyService;
import mz.multicore.erp.modules.documents.dto.DocumentTemplateDTO;
import mz.multicore.erp.modules.documents.model.DocumentType;
import mz.multicore.erp.modules.documents.service.DocumentConfigService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Service that generates the Formal Collection and Debt Regularisation Notice as an A4 PDF, using the company
 * template (MODELOS_DOCUMENTO_SPEC §3.5).
 */
@Service
public class DebtCollectionNoticePrintService {

    private final CreditRiskService creditRiskService;
    private final CompanyService companyService;
    private final DocumentConfigService documentConfigService;
    private final DebtCollectionNoticeDocumentRenderer documentRenderer;

    @Autowired
    public DebtCollectionNoticePrintService(CreditRiskService creditRiskService, CompanyService companyService,
            DocumentConfigService documentConfigService, DebtCollectionNoticeDocumentRenderer documentRenderer) {
        this.creditRiskService = creditRiskService;
        this.companyService = companyService;
        this.documentConfigService = documentConfigService;
        this.documentRenderer = documentRenderer;
    }

    public DebtCollectionNoticePrintService(CreditRiskService creditRiskService, CompanyService companyService,
            DocumentConfigService documentConfigService) {
        this(creditRiskService, companyService, documentConfigService, new DebtCollectionNoticeDocumentRenderer());
    }

    @Transactional(readOnly = true)
    public byte[] render(Long companyId, Long clientId, LocalDate referenceDate) {
        Company company = companyService.getCompanyById(companyId);
        if (company == null) {
            throw new BusinessRuleException("Empresa não encontrada: " + companyId);
        }
        DebtCollectionNoticeDTO notice = creditRiskService.getDebtCollectionNotice(clientId, referenceDate);
        DocumentTemplateDTO template = documentConfigService.getTemplate(companyId, DocumentType.COMMERCIAL);
        return documentRenderer.renderDocument(company, notice, template);
    }
}
