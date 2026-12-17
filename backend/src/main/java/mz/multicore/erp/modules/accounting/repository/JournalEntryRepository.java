package mz.multicore.erp.modules.accounting.repository;

import mz.multicore.erp.modules.accounting.model.JournalEntry;
import mz.multicore.erp.modules.accounting.model.JournalSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface JournalEntryRepository extends JpaRepository<JournalEntry, Long> {

    /** Entries of a period: the base query of the ledger and trial balance. */
    List<JournalEntry> findByCompanyIdAndEntryDateBetweenOrderByEntryDateAscIdAsc(
            Long companyId, LocalDate from, LocalDate to);

    Page<JournalEntry> findByCompanyIdOrderByEntryDateDescIdDesc(Long companyId, Pageable pageable);

    /**
     * Entry already generated for a document: prevents the same document from being posted twice
     * (a repeated HTTP request would duplicate sales in the accounting).
     */
    Optional<JournalEntry> findByCompanyIdAndSourceAndSourceDocumentId(
            Long companyId, JournalSource source, Long sourceDocumentId);
}
