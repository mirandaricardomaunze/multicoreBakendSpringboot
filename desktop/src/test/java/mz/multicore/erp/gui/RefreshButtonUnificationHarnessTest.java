package mz.multicore.erp.gui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Harness de docs/BOTAO_ACTUALIZAR_UNIFICADO_SPEC.md. */
class RefreshButtonUnificationHarnessTest {

    private static final Path GUI = Path.of("src", "main", "java", "mz", "multicore", "erp", "gui");
    private static final Path FACTORY = GUI.resolve(Path.of("components", "UiFormComponentStyler.java"));
    private static final Pattern HAND_BUILT_REFRESH =
            Pattern.compile("create(Primary|Secondary|Success)Button\\(\"Actualizar\"\\)|new ModernButton\\(\"Actualizar\"");

    @Test
    void refreshButtonsComeOnlyFromTheSharedFactory() throws IOException {
        List<String> offenders;
        try (Stream<Path> files = Files.walk(GUI)) {
            offenders = files.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> !p.endsWith(FACTORY))
                    .filter(RefreshButtonUnificationHarnessTest::buildsRefreshByHand)
                    .map(p -> GUI.relativize(p).toString())
                    .toList();
        }
        assertThat(offenders)
                .as("Botões \"Actualizar\" devem usar UIHelper.createRefreshButton(...)")
                .isEmpty();
    }

    @Test
    void physicalInventoryKeepsRefreshInHeaderAndFiltersOnOneRow() throws IOException {
        String panel = Files.readString(GUI.resolve(Path.of("inventory", "PhysicalInventoryPanel.java")));
        String view = Files.readString(GUI.resolve(Path.of("inventory", "PhysicalInventoryViewCoordinator.java")));

        assertThat(panel).contains("refreshBtn, printPdfBtn, sessionActionsMenu, newSessionBtn");
        assertThat(view).contains("TableFilter.bar(").doesNotContain("new GridLayout(2, 1");
    }

    /**
     * In a card with {@code tableCardTop} the refresh button is the first header action, never one more control in
     * the filter row (CRM, RH and the collection radar had it there; live review 2026-12-04).
     */
    @Test
    void refreshButtonsNeverSitInsideTheFilterRow() throws IOException {
        List<String> offenders;
        try (Stream<Path> files = Files.walk(GUI)) {
            offenders = files.filter(p -> p.toString().endsWith(".java"))
                    .flatMap(p -> refreshInsideFilterRow(p).stream())
                    .toList();
        }
        assertThat(offenders)
                .as("\"Actualizar\" vai para as acções do cabeçalho do cartão, não para TableFilter.bar(...)")
                .isEmpty();
    }

    private static List<String> refreshInsideFilterRow(Path file) {
        String source;
        try {
            source = Files.readString(file);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        if (!source.contains("tableCardTop(")) return List.of();
        List<String> found = new java.util.ArrayList<>();
        java.util.regex.Matcher names = Pattern.compile("(\\w+)\\s*=\\s*UIHelper\\.createRefreshButton").matcher(source);
        List<String> filterRows = filterRowArguments(source);
        while (names.find()) {
            Pattern name = Pattern.compile("\\b" + names.group(1) + "\\b");
            if (filterRows.stream().anyMatch(args -> name.matcher(args).find())) {
                found.add(GUI.relativize(file) + ": " + names.group(1));
            }
        }
        return found;
    }

    /** The arguments of every TableFilter.bar(...) and the filter array of TableFilter.toolbar(...), parentheses balanced. */
    private static List<String> filterRowArguments(String source) {
        List<String> rows = new java.util.ArrayList<>();
        for (String call : List.of("TableFilter.bar(", "TableFilter.toolbar(")) {
            int at = source.indexOf(call);
            while (at >= 0) {
                int open = at + call.length() - 1;
                int depth = 0;
                int close = open;
                for (int i = open; i < source.length(); i++) {
                    char c = source.charAt(i);
                    if (c == '(') depth++;
                    if (c == ')' && --depth == 0) { close = i; break; }
                }
                String args = source.substring(open + 1, close);
                if (call.contains("toolbar")) {
                    int brace = args.indexOf('}');
                    args = brace >= 0 ? args.substring(0, brace) : args;
                }
                rows.add(args);
                at = source.indexOf(call, close);
            }
        }
        return rows;
    }

    private static boolean buildsRefreshByHand(Path file) {
        try {
            return HAND_BUILT_REFRESH.matcher(Files.readString(file)).find();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
