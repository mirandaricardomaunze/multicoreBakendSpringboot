package mz.multicore.erp.modules.accounting.model;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.company.model.Company;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Journal entry: an accounting fact with its lines.
 *
 * <p>Own numbering (series {@code LC}) per company, like the other documents (V31).
 */
@Entity
@Table(name = "journal_entries", uniqueConstraints = @UniqueConstraint(
        name = "uk_journal_entries_company_number", columnNames = {"company_id", "entry_number"}))
@Getter
@Setter
public class JournalEntry extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entry_number", nullable = false, length = 40)
    private String entryNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    /** Date of the fact (not the date it was recorded). */
    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(name = "description", nullable = false, length = 300)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 30)
    private JournalSource source = JournalSource.MANUAL;

    /** Id of the source document (invoice, receipt, purchase), when the entry is automatic. */
    @Column(name = "source_document_id")
    private Long sourceDocumentId;

    /** Number of the source document, so the ledger is readable without fetching the document. */
    @Column(name = "source_document_number", length = 40)
    private String sourceDocumentNumber;

    @OneToMany(mappedBy = "entry", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<JournalLine> lines = new ArrayList<>();

    public void addLine(JournalLine line) {
        lines.add(line);
        line.setEntry(this);
    }

    public BigDecimal totalDebit() {
        return lines.stream().map(JournalLine::safeDebit).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalCredit() {
        return lines.stream().map(JournalLine::safeCredit).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Debit equals credit: the condition that defines double entry. */
    public boolean isBalanced() {
        return totalDebit().compareTo(totalCredit()) == 0;
    }

    /** There are class 6/7 lines still without a cost center (the save gate completes them with the default). */
    public boolean hasLinesMissingCostCenter() {
        return lines.stream().anyMatch(line -> line.requiresCostCenter() && line.getCostCenter() == null);
    }

    /**
     * Cost centers of the lines (docs/CENTROS_CUSTO_ORCAMENTO_SPEC.md §3.2, CC-04): required for classes 6 and 7,
     * forbidden for classes 1–5, active and belonging to the entry's company.
     */
    public void validateCostCenters() {
        Long companyId = company == null ? null : company.getId();
        for (JournalLine line : lines) {
            line.validateCostCenter(companyId);
        }
    }

    /**
     * <b>Single source</b> of entry validation. Called before saving, wherever the
     * entry comes from (manual or automatic): an unbalanced entry that gets saved is
     * a trial balance that never closes again, and nobody can say when it started.
     */
    public void validateForPosting() {
        if (lines.isEmpty()) {
            throw new BusinessRuleException("O lançamento tem de ter pelo menos duas partidas.");
        }
        if (lines.size() < 2) {
            throw new BusinessRuleException("Partida dobrada: um lançamento precisa de pelo menos duas partidas.");
        }
        if (entryDate == null) {
            throw new BusinessRuleException("A data do lançamento é obrigatória.");
        }
        for (JournalLine line : lines) {
            line.validate();
        }
        if (totalDebit().signum() <= 0) {
            throw new BusinessRuleException("O lançamento não movimenta valor nenhum.");
        }
        if (!isBalanced()) {
            throw new BusinessRuleException(String.format(
                    "Lançamento desequilibrado: débito %s diferente do crédito %s.",
                    DisplayNumbers.money(totalDebit()),
                    DisplayNumbers.money(totalCredit())));
        }
    }
}
