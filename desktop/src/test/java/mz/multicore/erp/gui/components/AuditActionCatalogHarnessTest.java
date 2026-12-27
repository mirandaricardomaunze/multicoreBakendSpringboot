package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every audit action the backend writes reads as Portuguese in Configurações › Auditoria: the live gallery showed
 * "Cotação: send" because unknown words fell through in English (docs/ORTOGRAFIA_SPEC.md, AUD-01).
 */
class AuditActionCatalogHarnessTest {

    private static final Pattern CALL = Pattern.compile("\\b(?:logCurrent|recordApproval|audit)\\(");
    private static final Pattern CODE = Pattern.compile("\"([A-Z][A-Z0-9]*(?:_[A-Z0-9]*)+)\"");
    /** Codes built as prefix + enum name. */
    private static final Map<String, List<String>> DYNAMIC = Map.of(
            "PROMOTION_", List.of("ACTIVATE", "DEACTIVATE"),
            "RETURNABLE_", List.of("OUT", "IN", "CHARGED"));

    @Test
    void aud01_cadaAccaoDoServidorTemFraseEmPortugues() throws IOException {
        Set<String> missing = new TreeSet<>();
        Set<String> codes = backendCodes();
        for (String code : codes) {
            if (!AuditActionCatalog.LABELS.containsKey(code)) missing.add(code);
        }
        assertThat(codes).as("o varrimento encontrou as acções do servidor").hasSizeGreaterThan(150);
        assertThat(missing).as("acrescentar a AuditActionCatalog").isEmpty();
    }

    @Test
    void aud02_frasesSemCodigosNemIngles() {
        Pattern leftover = Pattern.compile("\\b[A-Z]{3,}\\b|_|\\b(?:send|update|create|delete|save)\\b");
        AuditActionCatalog.LABELS.forEach((code, label) ->
                assertThat(leftover.matcher(label.replace("POS", "").replace("PIN", "")).find())
                        .as(code + " → " + label).isFalse());
        assertThat(AuditActionLabels.label("QUOTATION_SEND")).isEqualTo("Cotação: envio ao cliente");
    }

    private static Set<String> backendCodes() throws IOException {
        Path root = Files.isDirectory(Path.of("../backend/src/main/java")) ? Path.of("../backend/src/main/java")
                : Path.of("backend/src/main/java");
        Set<String> codes = new TreeSet<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                Matcher call = CALL.matcher(source);
                while (call.find()) {
                    Matcher code = CODE.matcher(firstArgument(source, call.end()));
                    while (code.find()) {
                        String value = code.group(1);
                        if (value.endsWith("_")) {
                            DYNAMIC.getOrDefault(value, List.of()).forEach(suffix -> codes.add(value + suffix));
                        } else {
                            codes.add(value);
                        }
                    }
                }
            }
        }
        return codes;
    }

    /** Text of the first argument: up to the first comma or closing parenthesis outside nested parentheses. */
    private static String firstArgument(String source, int from) {
        int depth = 0;
        boolean quoted = false;
        for (int i = from; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '"' && source.charAt(i - 1) != '\\') quoted = !quoted;
            if (quoted) continue;
            if (c == '(') depth++;
            if (c == ')' && depth-- == 0) return source.substring(from, i);
            if (c == ',' && depth == 0) return source.substring(from, i);
        }
        return "";
    }
}
