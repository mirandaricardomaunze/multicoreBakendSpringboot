package mz.multicore.erp.modules.accounting.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Manual journal entry for adjustments, amortization, or regularization. */
public record CreateJournalEntryRequest(
        @NotNull(message = "A data do lançamento é obrigatória.")
        LocalDate entryDate,

        @NotBlank(message = "A descrição do lançamento é obrigatória.") @Size(max = 500)
        String description,

        @NotEmpty(message = "O lançamento tem de ter partidas.")
        @Valid
        @Size(max = 20_000) List<Line> lines
) {

    /**
     * One posting: an account and either a debit <b>or</b> credit amount. {@code costCenterId} is optional: a line of
     * class 6/7 without it goes to the company's default centre; a line of classes 1–5 must not carry one.
     */
    public record Line(
            @NotBlank(message = "Indique a conta da partida.") @Size(max = 50)
            String accountCode,
            @PositiveOrZero BigDecimal debit,
            @PositiveOrZero BigDecimal credit,
            @Size(max = 500) String description,
            Long costCenterId
    ) {
        /** Line without an explicit cost centre (class 6/7 falls back to the default centre). */
        public Line(String accountCode, BigDecimal debit, BigDecimal credit, String description) {
            this(accountCode, debit, credit, description, null);
        }
    }
}
