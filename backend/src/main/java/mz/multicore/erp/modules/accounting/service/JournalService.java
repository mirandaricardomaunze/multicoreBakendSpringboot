package mz.multicore.erp.modules.accounting.service;

import mz.multicore.erp.architecture.events.JournalEntryPostedEvent;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.paging.PageQuery;
import mz.multicore.erp.architecture.paging.PageResponse;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.accounting.dto.CreateJournalEntryRequest;
import mz.multicore.erp.modules.accounting.dto.JournalEntryDTO;
import mz.multicore.erp.modules.accounting.dto.JournalLineDTO;
import mz.multicore.erp.modules.accounting.model.Account;
import mz.multicore.erp.modules.accounting.model.AccountClass;
import mz.multicore.erp.modules.accounting.model.CostCenter;
import mz.multicore.erp.modules.accounting.model.JournalEntry;
import mz.multicore.erp.modules.accounting.model.JournalLine;
import mz.multicore.erp.modules.accounting.model.JournalSource;
import mz.multicore.erp.modules.accounting.repository.JournalEntryRepository;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.company.service.CompanyService;
import mz.multicore.erp.modules.numbering.service.DocumentNumberService;
import mz.multicore.erp.modules.numbering.service.DocumentSeries;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Journal: where entries are born, manual or automatic.
 *
 * <p>A single save gate ({@link #save}): whether the entry comes from the accountant or from an
 * invoice, it goes through the same double-entry validation. An unbalanced entry that gets saved is
 * a trial balance that never closes again and nobody can say when it started.
 */
@Service
public class JournalService {

    private final JournalEntryRepository journalEntryRepository;
    private final ChartOfAccountsService chartOfAccountsService;
    private final DocumentNumberService documentNumberService;
    private final CompanyService companyService;
    private final AuditLogService auditLogService;
    private final CostCenterService costCenterService;
    private final ApplicationEventPublisher eventPublisher;
    private final AccountingPeriodGuard periodGuard;

    public JournalService(JournalEntryRepository journalEntryRepository,
                          ChartOfAccountsService chartOfAccountsService,
                          DocumentNumberService documentNumberService,
                          CompanyService companyService,
                          AuditLogService auditLogService,
                          CostCenterService costCenterService,
                          ApplicationEventPublisher eventPublisher,
                          AccountingPeriodGuard periodGuard) {
        this.journalEntryRepository = journalEntryRepository;
        this.chartOfAccountsService = chartOfAccountsService;
        this.documentNumberService = documentNumberService;
        this.companyService = companyService;
        this.auditLogService = auditLogService;
        this.costCenterService = costCenterService;
        this.eventPublisher = eventPublisher;
        this.periodGuard = periodGuard;
    }

    /** Lançamento manual do contabilista. */
    @Transactional
    public JournalEntryDTO createManualEntry(CreateJournalEntryRequest request) {
        PermissionGuard.requireManagerOrAdmin("lançar na contabilidade");
        Long companyId = CurrentUserContext.getCurrentCompanyId();

        JournalEntry entry = new JournalEntry();
        entry.setEntryDate(request.entryDate());
        entry.setDescription(request.description());
        entry.setSource(JournalSource.MANUAL);

        for (CreateJournalEntryRequest.Line line : request.lines()) {
            Account account = chartOfAccountsService.requirePostableAccount(companyId, line.accountCode());
            JournalLine journalLine = new JournalLine();
            journalLine.setAccount(account);
            journalLine.setDebit(line.debit());
            journalLine.setCredit(line.credit());
            journalLine.setDescription(line.description());
            journalLine.setCostCenter(costCenterOrNull(companyId, line.costCenterId()));
            entry.addLine(journalLine);
        }

        JournalEntry saved = save(entry, companyId);
        auditLogService.logCurrent("JOURNAL_ENTRY",
                "Lançamento manual " + saved.getEntryNumber() + ": " + saved.getDescription()
                        + " (" + saved.totalDebit() + " MT)");
        return toDTO(saved);
    }

    /**
     * Saves an already assembled entry (used by automatic entries).
     *
     * <p>Does no role guard: whoever records a sale does not have to be an accountant. The guard
     * is in the source operation (issuing an invoice already requires MANAGER/ADMIN).
     */
    @Transactional
    public JournalEntry save(JournalEntry entry, Long companyId) {
        // FP-02: nothing is posted with a date in a closed month, manual or automatic.
        if (periodGuard != null) periodGuard.requireOpen(companyId, entry.getEntryDate(), "lançar na contabilidade com essa data",
                "Use uma data do mês aberto.");
        entry.setCompany(companyService.getCurrentCompanyReference(companyId));
        fillMissingCostCenters(entry, () -> costCenterService.requireDefault(companyId));
        entry.validateForPosting();
        entry.validateCostCenters();
        if (entry.getEntryNumber() == null) {
            entry.setEntryNumber(documentNumberService.next(DocumentSeries.JOURNAL_ENTRY));
        }
        if (entry.getCreatedBy() == null) {
            entry.setCreatedBy(CurrentUserContext.getUsername());
        }
        JournalEntry saved = journalEntryRepository.save(entry);
        publishCostCenters(entry, companyId);
        return saved;
    }

    /** Notifies the budget alerts (§4.3) of the centers with costs (class 6) in this entry. */
    private void publishCostCenters(JournalEntry entry, Long companyId) {
        Set<Long> costCenterIds = entry.getLines().stream()
                .filter(line -> line.getCostCenter() != null)
                .filter(line -> line.getAccount().getAccountClass() == AccountClass.CUSTOS_E_PERDAS)
                .map(line -> line.getCostCenter().getId())
                .collect(Collectors.toSet());
        if (!costCenterIds.isEmpty()) {
            eventPublisher.publishEvent(new JournalEntryPostedEvent(companyId, entry.getEntryDate(), costCenterIds));
        }
    }

    /**
     * Center explicitly requested for a line (manual entry, expense, §3.2): must exist, belong to the
     * company and be active. {@code null} leaves the line without a center; if it is class 6/7, {@link #save} completes it
     * with the default center.
     */
    @Transactional(readOnly = true)
    public CostCenter costCenterOrNull(Long companyId, Long costCenterId) {
        return costCenterId == null ? null : costCenterService.requirePostable(companyId, costCenterId);
    }

    /**
     * Automatic entry for a document with a warehouse (CC-05, §3.2), before {@link #save}: class 6/7 lines without a
     * center go to the source warehouse's center; without a warehouse (or without an active warehouse center), to the default center.
     */
    @Transactional
    public void assignWarehouseCostCenter(JournalEntry entry, Long companyId, Long warehouseId) {
        fillMissingCostCenters(entry, () -> costCenterService.postingCenterOf(companyId, warehouseId));
    }

    /** Center of an automatic line that belongs to a specific warehouse (e.g. the sold part of import costs). */
    @Transactional
    public CostCenter costCenterOfWarehouse(Long companyId, Long warehouseId) {
        return costCenterService.postingCenterOf(companyId, warehouseId);
    }

    /** Class 6/7 lines without a center receive the given center (only looked up if there is any). */
    private static void fillMissingCostCenters(JournalEntry entry, Supplier<CostCenter> center) {
        if (!entry.hasLinesMissingCostCenter()) {
            return;
        }
        CostCenter resolved = center.get();
        entry.getLines().stream()
                .filter(line -> line.requiresCostCenter() && line.getCostCenter() == null)
                .forEach(line -> line.setCostCenter(resolved));
    }

    /**
     * Entry that already exists for a document: the guard against posting the same sale twice
     * when the HTTP request is repeated.
     */
    @Transactional(readOnly = true)
    public Optional<JournalEntry> findByDocument(Long companyId, JournalSource source, Long documentId) {
        return journalEntryRepository.findByCompanyIdAndSourceAndSourceDocumentId(companyId, source, documentId);
    }

    /** Page of the journal, from the newest entry to the oldest. */
    @Transactional(readOnly = true)
    public PageResponse<JournalEntryDTO> getJournalPage(Integer page, Integer size) {
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        return mz.multicore.erp.architecture.paging.PageResponseMapper.from(
                journalEntryRepository.findByCompanyIdOrderByEntryDateDescIdDesc(companyId, PageQuery.of(page, size)),
                JournalService::toDTO);
    }

    /** Entries of a period (base of the ledger and trial balance). */
    @Transactional(readOnly = true)
    public List<JournalEntry> findEntriesBetween(Long companyId, LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new BusinessRuleException("Indique o período (data inicial e final).");
        }
        if (to.isBefore(from)) {
            throw new BusinessRuleException("A data final não pode ser anterior à data inicial.");
        }
        return journalEntryRepository
                .findByCompanyIdAndEntryDateBetweenOrderByEntryDateAscIdAsc(companyId, from, to);
    }

    static JournalEntryDTO toDTO(JournalEntry entry) {
        List<JournalLineDTO> lines = entry.getLines().stream()
                .map(line -> new JournalLineDTO(
                        line.getId(),
                        line.getAccount().getCode(),
                        line.getAccount().getName(),
                        line.safeDebit(),
                        line.safeCredit(),
                        line.getDescription()))
                .toList();
        return new JournalEntryDTO(
                entry.getId(),
                entry.getEntryNumber(),
                entry.getEntryDate(),
                entry.getDescription(),
                entry.getSource(),
                entry.getSource().label(),
                entry.getSourceDocumentNumber(),
                entry.totalDebit().setScale(2, java.math.RoundingMode.HALF_UP),
                entry.totalCredit().setScale(2, java.math.RoundingMode.HALF_UP),
                lines);
    }

    static BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
