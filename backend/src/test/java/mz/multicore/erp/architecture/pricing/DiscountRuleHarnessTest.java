package mz.multicore.erp.architecture.pricing;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** DSC-02 and DSC-03 (docs/DESCONTOS_SPEC.md): the discount range is checked in one place, on every sales line. */
class DiscountRuleHarnessTest {

    private static final List<Path> ROOTS = List.of(Path.of("src/main/java"), Path.of("../desktop/src/main/java"));
    private static final Path SERVICES = Path.of("src/main/java/mz/multicore/erp/modules");

    /** A hand-written range check on a discount value, instead of {@link DiscountPercent} (tax rates are not discounts). */
    private static final Pattern AD_HOC_CHECK = Pattern.compile(
            "\\b\\w*(?i:discount)\\w*(?:\\(\\))?\\.(?:signum\\(\\)\\s*<\\s*0"
                    + "|compareTo\\((?:java\\.math\\.)?(?:BigDecimal\\.valueOf\\(100\\)|new BigDecimal\\(\"100\"\\))\\)\\s*>\\s*0)");

    /** Services that store the discount of a sales line. */
    private static final List<String> LINE_SERVICES = List.of(
            "comercial/service/QuotationLifecycleService.java",
            "comercial/service/ComercialOrderLifecycleService.java",
            "comercial/service/ComercialInvoiceLifecycleService.java",
            "pos/service/PosCheckoutAndPaymentService.java");

    @Test
    @DisplayName("DSC-02: nenhuma verificação de intervalo de desconto repetida fora de DiscountPercent")
    void rangeIsCheckedInOnePlace() {
        List<String> offenders = new ArrayList<>();
        for (Path root : ROOTS) {
            try (Stream<Path> files = Files.walk(root)) {
                files.filter(p -> p.toString().endsWith(".java"))
                        .filter(p -> !p.getFileName().toString().equals("DiscountPercent.java"))
                        .forEach(file -> {
                            List<String> lines = read(file);
                            for (int i = 0; i < lines.size(); i++) {
                                if (AD_HOC_CHECK.matcher(lines.get(i)).find()) offenders.add(file + ":" + (i + 1));
                            }
                        });
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        assertThat(offenders).as("use DiscountPercent.isValid/require").isEmpty();
    }

    @Test
    @DisplayName("DSC-03: cotação, encomenda, factura e POS recusam desconto negativo pela regra única")
    void everySalesLineUsesTheRule() {
        for (String service : LINE_SERVICES) {
            String source = String.join("\n", read(SERVICES.resolve(service)));
            assertThat(source).as(service).contains("DiscountPercent.require(");
        }
    }

    private static List<String> read(Path file) {
        try {
            return Files.readAllLines(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
