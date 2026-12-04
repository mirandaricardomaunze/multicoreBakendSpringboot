package mz.multicore.erp.gui.accounting;

import mz.multicore.erp.modules.accounting.dto.AccountingPeriodDTO;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The months shown in Contabilidade › Períodos: the last twelve, newest first. A month the server never saw is open
 * (docs/FECHO_PERIODO_SPEC.md §1), so it is shown as open without a record.
 */
final class AccountingPeriodRows {

    static final int MONTHS = 12;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private AccountingPeriodRows() {
    }

    record Row(YearMonth month, boolean closed, String closedBy, String closedAt, String reopenReason) {
        String label() {
            return String.format("%02d/%d", month.getMonthValue(), month.getYear());
        }

        String status() {
            return closed ? "Fechado" : "Aberto";
        }
    }

    static List<Row> build(YearMonth current, List<AccountingPeriodDTO> periods) {
        Map<YearMonth, AccountingPeriodDTO> known = periods.stream()
                .collect(Collectors.toMap(p -> YearMonth.of(p.year(), p.month()), Function.identity(), (a, b) -> a));
        List<Row> rows = new ArrayList<>(MONTHS);
        for (int i = 0; i < MONTHS; i++) {
            YearMonth month = current.minusMonths(i);
            AccountingPeriodDTO period = known.get(month);
            rows.add(period == null
                    ? new Row(month, false, "", "", "")
                    : new Row(month, period.closed(), nz(period.closedBy()),
                    period.closedAt() == null ? "" : period.closedAt().format(WHEN), nz(period.reopenReason())));
        }
        return rows;
    }

    private static String nz(String value) {
        return value == null ? "" : value;
    }
}
