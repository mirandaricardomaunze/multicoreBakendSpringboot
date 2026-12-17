package mz.multicore.erp.modules.printing;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyService;
import mz.multicore.erp.modules.printing.dto.TableExportRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Export of a desktop listing to PDF, <b>with the company details</b>.
 *
 * <p>Until now the desktop drew these exports on its own: title, table, and nothing else. They came out
 * as sheets with no name, no NUIT and no address: paper that does not identify who issued it, and that
 * {@code DADOS_EMPRESA_DOCUMENTOS_SPEC} requires to be identified on <i>every</i> printable
 * document. The desktop is a thin client and does not hold the company; the server does. So the
 * listing goes up, and a PDF comes down.</p>
 *
 * <p>One responsibility: take the rows the operator is looking at and return them as a PDF with the
 * same header the invoice, delivery note and receipt use ({@link CompanyHeaderRenderer}).</p>
 */
@Service
public class TableExportPrintService {

    /** Safety ceiling: a screen listing does not have hundreds of thousands of rows. */
    static final int MAX_ROWS = 20_000;
    static final int MAX_COLUMNS = 40;

    private final CompanyService companyService;

    public TableExportPrintService(CompanyService companyService) {
        this.companyService = companyService;
    }

    @Transactional(readOnly = true)
    public byte[] render(Long companyId, TableExportRequest request) {
        validate(request);
        Company company = companyService.getCompanyById(companyId);
        return TablePdfExporter.render(company, request.title(),
                request.headers().toArray(new String[0]), toGrid(request));
    }

    private void validate(TableExportRequest request) {
        int columns = request.headers().size();
        if (columns > MAX_COLUMNS) {
            throw new BusinessRuleException(
                    "O relatório tem colunas a mais (" + columns + "); o máximo é " + MAX_COLUMNS + ".");
        }
        if (request.rows().size() > MAX_ROWS) {
            throw new BusinessRuleException("O relatório tem linhas a mais ("
                    + request.rows().size() + "); o máximo é " + MAX_ROWS + ". Filtre a listagem.");
        }
    }

    /**
     * Normalises the grid: a short row is padded with blanks and a long row is truncated,
     * so the number of cells never misaligns the PDF table.
     */
    private String[][] toGrid(TableExportRequest request) {
        int columns = request.headers().size();
        List<List<String>> rows = request.rows();
        String[][] grid = new String[rows.size()][columns];
        for (int row = 0; row < rows.size(); row++) {
            List<String> cells = rows.get(row);
            for (int column = 0; column < columns; column++) {
                String value = cells != null && column < cells.size() ? cells.get(column) : null;
                grid[row][column] = value == null ? "" : value;
            }
        }
        return grid;
    }
}
