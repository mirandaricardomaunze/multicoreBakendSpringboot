package mz.multicore.erp.modules.recurring.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.service.ClientLookup;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.recurring.dto.CreateRecurringContractRequest;
import mz.multicore.erp.modules.recurring.dto.RecurringContractDTO;
import mz.multicore.erp.modules.recurring.model.BillingFrequency;
import mz.multicore.erp.modules.recurring.model.ContractStatus;
import mz.multicore.erp.modules.recurring.model.RecurringContract;
import mz.multicore.erp.modules.recurring.repository.RecurringContractRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Creates recurring contracts and changes their status. Contract numbers are unique per company and the start
 * date is mandatory.
 */
@Component
public class RecurringContractLifecycleService {

    private final RecurringContractRepository contractRepository;
    private final CompanyLookup companyLookup;
    private final ClientLookup clientLookup;
    private final RecurringContractStatusChange statusChange;

    public RecurringContractLifecycleService(
            RecurringContractRepository contractRepository,
            CompanyLookup companyLookup,
            ClientLookup clientLookup,
            RecurringContractStatusChange statusChange
    ) {
        this.contractRepository = contractRepository;
        this.companyLookup = companyLookup;
        this.clientLookup = clientLookup;
        this.statusChange = statusChange;
    }

    public List<RecurringContractDTO> listContracts(Long companyId) {
        if (companyId == null) throw new BusinessRuleException("A empresa activa é obrigatória.");
        return contractRepository.findByCompanyIdWithClient(companyId).stream().map(this::toDTO).toList();
    }

    public RecurringContractDTO getContract(Long companyId, Long id) {
        if (companyId == null) throw new BusinessRuleException("A empresa activa é obrigatória.");
        RecurringContract contract = contractRepository.findByIdAndCompanyIdWithClient(companyId, id)
                .orElseThrow(() -> new BusinessRuleException("Contrato não encontrado: " + id));
        return toDTO(contract);
    }

    public RecurringContractDTO createContract(Long companyId, CreateRecurringContractRequest request) {
        if (companyId == null) throw new BusinessRuleException("A empresa activa é obrigatória.");
        String number = request.contractNumber().trim().toUpperCase();

        if (contractRepository.existsByCompanyIdAndContractNumber(companyId, number)) {
            throw new BusinessRuleException("Já existe um contrato registado com o número '" + number + "'.");
        }

        Company company = companyLookup.require(companyId);
        Client client = clientLookup.require(request.customerId());

        if (request.startDate() == null) {
            throw new BusinessRuleException("A data de início do contrato é obrigatória.");
        }
        if (request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw new BusinessRuleException("A data de término não pode ser anterior à data de início.");
        }

        RecurringContract contract = new RecurringContract();
        contract.setCompany(company);
        contract.setClient(client);
        contract.setContractNumber(number);
        contract.setDescription(request.description().trim());
        contract.setStatus(ContractStatus.ACTIVE);
        contract.setFrequency(request.frequency() != null ? request.frequency() : BillingFrequency.MONTHLY);
        contract.setBillingDayOfMonth(request.billingDayOfMonth());
        contract.setFixedAmount(request.fixedAmount());
        contract.setStartDate(request.startDate());
        contract.setEndDate(request.endDate());
        contract.setAutoRenew(request.autoRenew());
        contract.setNextBillingDate(calculateInitialBillingDate(request.startDate(), request.billingDayOfMonth()));

        return toDTO(contractRepository.save(contract));
    }

    /**
     * Changes the status along the allowed transitions ({@link ContractStatus#canChangeTo}). Reactivating a suspended
     * contract skips the suspended periods unless {@code billMissedPeriods}.
     */
    public RecurringContractDTO updateStatus(Long companyId, Long id, ContractStatus newStatus, boolean billMissedPeriods) {
        if (newStatus == null) throw new BusinessRuleException("O novo estado do contrato é obrigatório.");
        RecurringContract contract = require(companyId, id);
        statusChange.change(contract, newStatus, LocalDate.now(), billMissedPeriods);
        return toDTO(contract);
    }

    /** Periods a suspended contract has not billed until today (shown before reactivating). */
    public List<LocalDate> missedPeriods(Long companyId, Long id) {
        return statusChange.missedPeriods(require(companyId, id), LocalDate.now());
    }

    private RecurringContract require(Long companyId, Long id) {
        if (companyId == null) throw new BusinessRuleException("A empresa activa é obrigatória.");
        return contractRepository.findByIdAndCompanyIdWithClient(companyId, id)
                .orElseThrow(() -> new BusinessRuleException("Contrato não encontrado: " + id));
    }

    private LocalDate calculateInitialBillingDate(LocalDate startDate, int targetDay) {
        YearMonth ym = YearMonth.from(startDate);
        int day = Math.min(targetDay, ym.lengthOfMonth());
        LocalDate candidate = ym.atDay(day);
        if (candidate.isBefore(startDate)) {
            YearMonth nextYm = ym.plusMonths(1);
            return nextYm.atDay(Math.min(targetDay, nextYm.lengthOfMonth()));
        }
        return candidate;
    }

    public RecurringContractDTO toDTO(RecurringContract c) {
        return new RecurringContractDTO(
                c.getId(), c.getCompany().getId(), c.getContractNumber(),
                c.getClient().getId(), c.getClient().getName(), c.getClient().getTaxId(),
                c.getDescription(), c.getStatus(), c.getFrequency(),
                c.getBillingDayOfMonth(), c.getFixedAmount(),
                c.getStartDate(), c.getEndDate(), c.getNextBillingDate(),
                c.getLastBilledDate(), c.isAutoRenew()
        );
    }
}
