package mz.multicore.erp.architecture;

import mz.multicore.erp.architecture.format.DisplayLocale;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Ver FORMATO_NUMERICO_SPEC: o servidor pode correr com qualquer locale. */
class DisplayNumberFormatHarnessTest {
    private static final Pattern UNLOCALISED_GROUPING = Pattern.compile("String\\.format\\(\"[^\"]*%,");

    private static Path sources() {
        Path fromModule = Path.of("src/main/java");
        return Files.isDirectory(fromModule) ? fromModule : Path.of("backend").resolve(fromModule);
    }

    @Test
    void fn01_valoresUsamPontoNoMilharEVirgulaNosDecimais() {
        assertThat(String.format(DisplayLocale.NUMBERS, "%,.2f MT", 1500.5)).isEqualTo("1.500,50 MT");
    }

    @Test
    void fn02_backendNaoFormataMilharesComLocaleDoServidor() throws IOException {
        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.walk(sources())) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                List<String> lines = Files.readAllLines(file);
                for (int i = 0; i < lines.size(); i++) {
                    if (UNLOCALISED_GROUPING.matcher(lines.get(i)).find()) {
                        violations.add(file.getFileName() + ":" + (i + 1));
                    }
                }
            }
        }
        assertThat(violations).isEmpty();
    }

    /** Documentos impressos não escrevem "1460.00" nem "0.25": passam por MoneyFormat. */
    @Test
    void fn07_documentosImpressosNaoEscrevemDecimaisComPonto() throws IOException {
        Path printing = sources().resolve("mz/multicore/erp/modules/printing");
        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.walk(printing)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                List<String> lines = Files.readAllLines(file);
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i);
                    if (line.contains(".toPlainString()") && !line.contains(".toPlainString().replace('.', ',')")) {
                        violations.add(file.getFileName() + ":" + (i + 1));
                    }
                }
            }
        }
        assertThat(violations).as("usar MoneyFormat.formatPlain / formatQty").isEmpty();
    }

    /** Mensagens de regra de negócio falam com pessoas: "1.460,00 MT", não "1460.00". */
    @Test
    void fn11_mensagensDeNegocioNaoEscrevemDecimaisComPonto() throws IOException {
        Pattern exception = Pattern.compile("new BusinessRuleException\\((.*?)\\);", Pattern.DOTALL);
        Pattern raw = Pattern.compile("\\.toPlainString\\(\\)|%\\.\\d+f");
        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.walk(sources())) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                var matcher = exception.matcher(source);
                while (matcher.find()) {
                    if (raw.matcher(matcher.group(1)).find()) {
                        int line = source.substring(0, matcher.start()).split("\n", -1).length;
                        violations.add(file.getFileName() + ":" + line);
                    }
                }
            }
        }
        assertThat(violations).as("usar DisplayNumbers.money / qty").isEmpty();
    }

    /**
     * FN-12: a value or quantity glued to a text ("Total: " + invoice.getTotalAmount()) prints "8364.18" — in audit
     * entries, notifications, toasts and thermal slips. It goes through DisplayNumbers.money / qty. Idempotency
     * fingerprints call .stripTrailingZeros().toPlainString() on purpose and are not matched.
     */
    @Test
    void fn12_textoNaoColaValoresEmBruto() throws IOException {
        String value = "(?:\\w+(?:\\(\\))?\\.)*(?:get)?\\w*(?:Amount|Total|Price|Quantity|Balance|Cost|Salary"
                + "|amount|total|price|quantity|balance|cost|minStock)\\(\\)";
        Pattern glued = Pattern.compile("\"\\s*\\+\\s*(" + value + ")(?!\\s*\\.)|(" + value + ")\\s*\\+\\s*\"");
        List<String> violations = new ArrayList<>();
        Path desktop = Files.isDirectory(Path.of("src/main/java")) ? Path.of("../desktop/src/main/java")
                : Path.of("desktop/src/main/java");
        for (Path root : List.of(sources(), desktop)) {
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                    String source = Files.readString(file);
                    var matcher = glued.matcher(source);
                    while (matcher.find()) {
                        String expr = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
                        int line = source.substring(0, matcher.start()).split("\n", -1).length;
                        if (INTEGER_QUANTITIES.contains(expr)) continue;
                        violations.add(file.getFileName() + ":" + line + " " + expr);
                    }
                }
            }
        }
        assertThat(violations).as("usar DisplayNumbers.money / qty (FORMATO_NUMERICO_SPEC FN-12)").isEmpty();
    }

    /** Integer counts (Integer/int), where there is no decimal to format. */
    private static final List<String> INTEGER_QUANTITIES = List.of("p.buyQuantity()", "p.payQuantity()");

    /** FN-13: no "dia(s)" / "útil(eis)" in text for people; DisplayDurations writes singular and plural. */
    @Test
    void fn13_textoSemPluraisEntreParenteses() throws IOException {
        Pattern parenthesisPlural = Pattern.compile("\"[^\"]*\\w\\((?:s|es|eis|ões)\\)[^\"]*\"");
        // Not read by shop staff: technical logs and comments. The EPI delivery term keeps the "o(s)" usual in
        // legal templates (QualityEquipmentDocumentRenderer), reviewed with the legal text.
        Pattern exempt = Pattern.compile("^\\s*(?:\\*|//)|\\blog\\.(?:warn|info|debug|error)\\(");
        Path desktop = Files.isDirectory(Path.of("src/main/java")) ? Path.of("../desktop/src/main/java")
                : Path.of("desktop/src/main/java");
        List<String> violations = new ArrayList<>();
        for (Path root : List.of(sources(), desktop)) {
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                    List<String> lines = Files.readAllLines(file);
                    for (int i = 0; i < lines.size(); i++) {
                        String line = lines.get(i);
                        if (exempt.matcher(line).find() || file.endsWith("QualityEquipmentDocumentRenderer.java")) continue;
                        if (parenthesisPlural.matcher(line).find()) violations.add(file.getFileName() + ":" + (i + 1));
                    }
                }
            }
        }
        assertThat(violations).as("usar DisplayDurations (FORMATO_NUMERICO_SPEC FN-13)").isEmpty();
    }

    @Test
    void fn13_duracoesComSingularEPlural() {
        assertThat(mz.multicore.erp.architecture.format.DisplayDurations.days(1)).isEqualTo("1 dia");
        assertThat(mz.multicore.erp.architecture.format.DisplayDurations.days(-5)).isEqualTo("5 dias");
        assertThat(mz.multicore.erp.architecture.format.DisplayDurations.workingDays(3)).isEqualTo("3 dias úteis");
        assertThat(mz.multicore.erp.architecture.format.DisplayDurations.elapsed(14)).isEqualTo("14 dias");
        assertThat(mz.multicore.erp.architecture.format.DisplayDurations.elapsed(2476)).isEqualTo("6 anos e 9 meses");
        assertThat(mz.multicore.erp.architecture.format.DisplayDurations.elapsed(365)).isEqualTo("1 ano");
    }

    @Test
    void fn11_formatadorPartilhado() {
        assertThat(mz.multicore.erp.architecture.format.DisplayNumbers.money(new java.math.BigDecimal("1460")))
                .isEqualTo("1.460,00");
        assertThat(mz.multicore.erp.architecture.format.DisplayNumbers.qty(new java.math.BigDecimal("2.500")))
                .isEqualTo("2,5");
        assertThat(mz.multicore.erp.architecture.format.DisplayNumbers.qty(new java.math.BigDecimal("1000")))
                .isEqualTo("1.000");
    }
}
