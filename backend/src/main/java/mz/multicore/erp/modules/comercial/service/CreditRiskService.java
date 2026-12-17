package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.modules.approvals.dto.ApprovalRequestDTO;
import mz.multicore.erp.modules.approvals.service.ApprovalRequestLookup;
import mz.multicore.erp.modules.approvals.service.ApprovalService;
import mz.multicore.erp.modules.comercial.dto.ClientCreditRiskDTO;
import mz.multicore.erp.modules.comercial.dto.CreditExceptionApprovalRequest;
import mz.multicore.erp.modules.comercial.dto.CreditRiskSummaryDTO;
import mz.multicore.erp.modules.comercial.dto.DebtCollectionNoticeDTO;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.repository.ClientRepository;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import mz.multicore.erp.modules.company.service.CompanyService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Orquestrador executivo de gestão de risco de crédito, matriz de aging e cobrança formal.
 * Delega para colaboradores especializados respeitando os limites físicos de linhas.
 */
@Service
public class CreditRiskService {

    public static final String APPROVAL_DOC_TYPE_CREDIT_EXCEPTION = "CREDIT_EXCEPTION";
    public static final int MAX_ALLOWED_OVERDUE_DAYS = 30;

    private final CreditRiskAssessmentService assessmentService;
    private final CreditControlService controlService;
    private final DebtCollectionNoticeService noticeService;

    @Autowired
    public CreditRiskService(
            CreditRiskAssessmentService assessmentService,
            CreditControlService controlService,
            DebtCollectionNoticeService noticeService
    ) {
        this.assessmentService = assessmentService;
        this.controlService = controlService;
        this.noticeService = noticeService;
    }

    /**
     * Backward-compatibility constructor for legacy tests and manual instantiation with repositories.
     */
    public CreditRiskService(
            InvoiceRepository invoiceRepository,
            ClientRepository clientRepository,
            ApprovalRequestLookup approvalRequestLookup,
            ApprovalService approvalService,
            CompanyService companyService
    ) {
        this.assessmentService = new CreditRiskAssessmentService(
                invoiceRepository, clientRepository, approvalRequestLookup);
        this.controlService = new CreditControlService(
                invoiceRepository, clientRepository, approvalRequestLookup, approvalService);
        this.noticeService = new DebtCollectionNoticeService(
                invoiceRepository, clientRepository, companyService);
    }

    /**
     * Executive summary of the credit portfolio for the dashboard and decision makers.
     */
    @Transactional(readOnly = true)
    public CreditRiskSummaryDTO getSummary(LocalDate referenceDate) {
        return assessmentService.getSummary(referenceDate);
    }

    /**
     * Detailed risk and aging list for all customers with debt or an active limit.
     */
    @Transactional(readOnly = true)
    public List<ClientCreditRiskDTO> getClientsRisk(LocalDate referenceDate) {
        return assessmentService.getClientsRisk(referenceDate);
    }

    /**
     * Validates whether granting credit is allowed, taking arrears and the financial limit into account.
     */
    @Transactional(readOnly = true)
    public void assertCreditAllowed(Client client, BigDecimal newDebt, LocalDate referenceDate) {
        controlService.assertCreditAllowed(client, newDebt, referenceDate);
    }

    /**
     * Submits a formal credit exception request for approval by Management.
     */
    @Transactional
    public ApprovalRequestDTO requestCreditException(CreditExceptionApprovalRequest req) {
        return controlService.requestCreditException(req);
    }

    /**
     * Prepares the consolidated data for a customer's Formal Collection Notice.
     */
    @Transactional(readOnly = true)
    public DebtCollectionNoticeDTO getDebtCollectionNotice(Long clientId, LocalDate referenceDate) {
        return noticeService.getDebtCollectionNotice(clientId, referenceDate);
    }
}
