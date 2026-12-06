package mz.multicore.erp.gui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Harness of docs/DIALOGOS_SPEC.md: one dialog design and messages that say what happened to which record. */
class DialogMessagesHarnessTest {

    private static final Path GUI = Path.of("src/main/java/mz/multicore/erp/gui");
    private static final Pattern SUCCESS_CALL = Pattern.compile("ToastManager\\.success\\(|showSuccess\\(|FeedbackType\\.SUCCESS");
    private static final Pattern LITERAL = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");

    private static List<Path> sources() throws IOException {
        try (Stream<Path> files = Files.walk(GUI)) {
            return files.filter(p -> p.toString().endsWith(".java")).toList();
        }
    }

    @Test
    void dg01_detailDialogsUseTheSharedHeader() throws IOException {
        String source = Files.readString(GUI.resolve("components/ExecutiveDetailDialog.java"));
        assertThat(source).contains("UIHelper.buildPremiumHeader(").contains("DialogChrome.FOOTER");
    }

    /** Every form dialog says, under its title, what it does: the 5-argument constructor with a real subtitle. */
    @Test
    void dg02_everyFormDialogHasItsOwnSubtitle() throws IOException {
        List<String> offenders = new ArrayList<>();
        for (Path file : sources()) {
            // The message box is itself the message: its body says what the title announces.
            if (file.getFileName().toString().equals("ModernMessageDialog.java")) continue;
            String source = Files.readString(file);
            int at = source.indexOf("new ModernFormDialog(");
            while (at >= 0) {
                String lineStart = source.substring(source.lastIndexOf('\n', at) + 1, at).trim();
                if (lineStart.startsWith("*") || lineStart.startsWith("//")) {
                    at = source.indexOf("new ModernFormDialog(", at + 1);
                    continue;
                }
                List<String> args = arguments(source, at + "new ModernFormDialog(".length());
                String subtitle = args.size() >= 5 ? args.get(3).trim() : "";
                if (subtitle.isEmpty() || subtitle.equals("null") || subtitle.equals("\"\"")) {
                    offenders.add(GUI.relativize(file) + ":" + (source.substring(0, at).split("\n").length));
                }
                at = source.indexOf("new ModernFormDialog(", at + 1);
            }
        }
        assertThat(offenders).as("diálogos sem subtítulo próprio").isEmpty();
    }

    /** Result messages name what happened, plainly: no "com sucesso", no exclamation marks. */
    @Test
    void dg03_resultMessagesArePlainAndSpecific() throws IOException {
        List<String> offenders = new ArrayList<>();
        for (Path file : sources()) {
            if (file.getFileName().toString().equals("ToastManager.java")) continue;
            List<String> lines = Files.readAllLines(file);
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                if (line.contains("log.") || line.contains("LOG.")) continue;
                Matcher literal = LITERAL.matcher(line);
                while (literal.find()) {
                    String text = literal.group(1);
                    boolean success = SUCCESS_CALL.matcher(line).find();
                    if (text.contains("com sucesso") || (success && text.trim().endsWith("!"))) {
                        offenders.add(GUI.relativize(file) + ":" + (i + 1) + " \"" + text + "\"");
                    }
                }
            }
        }
        assertThat(offenders).as("mensagens genéricas").isEmpty();
    }

    private static List<String> arguments(String source, int from) {
        List<String> args = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        boolean quoted = false;
        for (int i = from; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '"' && source.charAt(i - 1) != '\\') quoted = !quoted;
            if (!quoted && (c == '(' || c == '[' || c == '{')) depth++;
            if (!quoted && (c == ')' || c == ']' || c == '}')) {
                if (depth == 0) {
                    args.add(current.toString());
                    return args;
                }
                depth--;
            }
            if (!quoted && c == ',' && depth == 0) {
                args.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        return args;
    }
}
