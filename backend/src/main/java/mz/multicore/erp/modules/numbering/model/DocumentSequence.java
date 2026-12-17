package mz.multicore.erp.modules.numbering.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/**
 * Counter persisted per (company, series, year) used to issue sequential, gapless
 * document numbers, as required by the AT/SAF-T.
 *
 * Numbering is <b>per company</b>: each company (taxpayer/NUIT) has its own sequence,
 * so there are no gaps caused by documents from other companies. Concurrent access is
 * serialised by a pessimistic lock in {@code DocumentNumberService}.
 */
@Entity
@Table(
        name = "document_sequences",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_document_sequence_company_series_year",
                columnNames = {"company_id", "series", "doc_year"})
)
@Getter
@Setter
public class DocumentSequence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "series", nullable = false)
    private String series;

    // "year" is a reserved word in SQL (H2/Postgres) — map to a non-reserved column.
    @Column(name = "doc_year", nullable = false)
    private int year;

    @Column(name = "last_number", nullable = false)
    private long lastNumber;
}
