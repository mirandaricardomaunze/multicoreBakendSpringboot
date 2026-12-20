package mz.multicore.erp.modules.numbering.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.numbering.model.DocumentSequence;
import mz.multicore.erp.modules.numbering.repository.DocumentSequenceRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;

/**
 * Issues sequential, gapless and concurrency-safe document numbers,
 * per series and per year — as required by the AT/SAF-T.
 *
 * The increment runs in the caller's transaction (Propagation.MANDATORY indirectly
 * via REQUIRED) under a pessimistic lock; this way the number is only "consumed" if the
 * business operation commits. If the transaction rolls back, the counter
 * rolls back with it — avoiding gaps.
 *
 * <p>The <b>creation</b> of the series row is different: it runs in a separate transaction. The load test of
 * 2026-11-07 showed why: five workstations issuing the first invoice of the year at the same time all tried to
 * create it; in PostgreSQL the rejected INSERT aborts the caller's transaction and leaves the Hibernate session
 * unusable, and four sales ended with a 500 error. Creating it separately isolates that rejection, and
 * {@link DocumentSequenceBootstrap} creates the series for the current and the next year at startup, so that the
 * race almost never happens (including at the year rollover).
 */
@Service
public class DocumentNumberService {

    private final DocumentSequenceRepository repository;
    /** Null only in the old tests' constructor: there the series is created in the same transaction. */
    private final TransactionTemplate ownTransaction;

    @Autowired
    public DocumentNumberService(DocumentSequenceRepository repository, PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.ownTransaction = new TransactionTemplate(transactionManager);
        this.ownTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public DocumentNumberService(DocumentSequenceRepository repository) {
        this.repository = repository;
        this.ownTransaction = null;
    }

    /**
     * Returns the next number of the given series, <b>for the active company</b> and the current year,
     * in the format {@code SERIE-ANO/N} (e.g. {@code FT-2026/1}). Each company (NUIT) has its own
     * gapless sequence — documents from other companies do not create gaps.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public String next(String series) {
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        if (companyId == null) {
            throw new BusinessRuleException("Empresa activa em falta para numerar o documento.");
        }
        int year = LocalDate.now().getYear();

        DocumentSequence sequence = repository.lockByCompanyAndSeriesAndYear(companyId, series, year)
                .orElseGet(() -> {
                    ensureSequence(companyId, series, year);
                    return repository.lockByCompanyAndSeriesAndYear(companyId, series, year)
                            .orElseThrow(() -> new IllegalStateException("A série " + series + " não ficou disponível."));
                });

        long number = sequence.getLastNumber() + 1;
        sequence.setLastNumber(number);
        repository.save(sequence);

        return series + "-" + year + "/" + number;
    }

    /**
     * Ensures the series exists, at zero if it is new. A rejection by the unique key means
     * another workstation created it at the same instant, and that is fine: it is not an error.
     */
    public void ensureSequence(Long companyId, String series, int year) {
        if (ownTransaction == null) {
            insertIfMissing(companyId, series, year);
            return;
        }
        try {
            ownTransaction.executeWithoutResult(status -> insertIfMissing(companyId, series, year));
        } catch (DataIntegrityViolationException createdByAnotherTerminal) {
            // Outro posto ganhou a corrida; a série dele serve.
        }
    }

    private void insertIfMissing(Long companyId, String series, int year) {
        if (repository.lockByCompanyAndSeriesAndYear(companyId, series, year).isPresent()) return;
        DocumentSequence sequence = new DocumentSequence();
        sequence.setCompanyId(companyId);
        sequence.setSeries(series);
        sequence.setYear(year);
        sequence.setLastNumber(0);
        repository.saveAndFlush(sequence);
    }
}
