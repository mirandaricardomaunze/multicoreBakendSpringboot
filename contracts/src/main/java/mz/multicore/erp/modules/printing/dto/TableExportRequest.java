package mz.multicore.erp.modules.printing.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * A desktop listing, as it is on screen, on its way to PDF.
 *
 * <p>The client sends what it showed — headers and rows already formatted — because that is what the
 * operator saw and what they expect on paper. The one that adds the company header (name,
 * NUIT, address, phone, email, logo) is the server: the company data lives there, and the
 * desktop is a thin client that does not know it.</p>
 */
public record TableExportRequest(
        @NotBlank(message = "O título do relatório é obrigatório.")
        @Size(max = 4_000) String title,

        @NotEmpty(message = "O relatório tem de ter pelo menos uma coluna.")
        @Size(max = 2_000) List<String> headers,

        @Size(max = 20_000) List<List<String>> rows
) {
    /** Never returns {@code null} — an empty listing is a report with no rows, not an error. */
    public List<List<String>> rows() {
        return rows == null ? List.of() : rows;
    }
}
