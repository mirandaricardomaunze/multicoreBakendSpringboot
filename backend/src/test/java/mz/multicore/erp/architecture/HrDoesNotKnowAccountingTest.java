package mz.multicore.erp.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * RHC-54 of the HR harness: <b>HR does not know accounting</b>.
 *
 * <p>Payroll now reaches the ledger and the trial balance (§B5), and there were two ways to get there. The
 * easy one was for {@code HRService} to call the journal entry service, and it would work. But it created
 * the dependency that the commercial module deliberately does not have: HR would have to know what a
 * double entry is in order to pay a salary, and changing the chart of accounts would break payroll.
 *
 * <p>The link is made by <b>event</b> ({@code PayslipPaidEvent},
 * {@code PayrollLiabilityDeliveredEvent}), like the commercial module's {@code SaleRegisteredEvent}. This
 * guard exists because the difference between the two solutions cannot be seen by running the program: both
 * produce the same journal entry. It only shows up in an import.
 */
class HrDoesNotKnowAccountingTest {

    private static final Path HR = Path.of("src", "main", "java", "mz", "multicore", "erp",
            "modules", "hr");

    @Test
    void hrModuleHasNoImportFromAccounting() throws IOException {
        List<String> offenders;
        try (Stream<Path> sources = Files.walk(HR)) {
            offenders = sources
                    .filter(path -> path.toString().endsWith(".java"))
                    .filter(HrDoesNotKnowAccountingTest::importsAccounting)
                    .map(Path::toString)
                    .toList();
        }

        assertThat(offenders)
                .as("ficheiros do módulo RH que importam a contabilidade — a ligação tem de ser por "
                        + "evento (PayslipPaidEvent), não por chamada directa")
                .isEmpty();
    }

    /** The reverse too: accounting listens to events, it does not go fetch payslips from HR. */
    @Test
    void accountingPostingReadsEventsAndNotHrEntities() throws IOException {
        String posting = Files.readString(Path.of("src", "main", "java", "mz", "multicore", "erp",
                "modules", "accounting", "service", "AutomaticPostingService.java"));

        assertThat(posting)
                .as("o serviço de lançamentos automáticos não pode depender do modelo do RH")
                .doesNotContain("modules.hr.model")
                .doesNotContain("modules.hr.repository")
                .doesNotContain("modules.hr.service");
        assertThat(posting)
                .as("mas tem de ouvir os eventos da folha")
                .contains("PayslipPaidEvent")
                .contains("PayrollLiabilityDeliveredEvent");
    }

    private static boolean importsAccounting(Path source) {
        try {
            return Files.readString(source).contains("mz.multicore.erp.modules.accounting");
        } catch (IOException ex) {
            throw new IllegalStateException("Não foi possível ler " + source, ex);
        }
    }
}
