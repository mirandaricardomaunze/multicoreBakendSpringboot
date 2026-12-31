package mz.multicore.erp.gui;

import mz.multicore.erp.gui.components.OwnDocumentsNotice;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * VS-UI-02 (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §7.6 and §7.7): the desktop sales lists say when they only show the
 * user's own documents, as the server tells them, and no screen filters by the creator by itself.
 */
@DisplayName("Harness da visibilidade do Vendedor no desktop (VS-UI-02)")
class SellerVisibilityUiHarnessTest {

    private static final Path GUI = Path.of("src/main/java/mz/multicore/erp/gui");
    private static final List<Path> SALES_LISTS = List.of(
            GUI.resolve("commercial/QuotationsPanel.java"),
            GUI.resolve("CommercialOrdersView.java"),
            GUI.resolve("CommercialInvoicesView.java"),
            GUI.resolve("PosSalesHistoryPanel.java"));
    /** Comparing the creator with the signed-in user outside the separation-of-duties check (selfApprovalReason). */
    private static final Pattern CREATOR_FILTER = Pattern.compile(
            "(?m)^(?!.*selfApprovalReason).*(?:createdBy\\(\\)[^;\\n]*(?:SignedInUser|username)"
                    + "|(?:SignedInUser|username)[^;\\n]*createdBy\\(\\))");

    @Test
    @DisplayName("VS-UI-02: o aviso tem o texto da SPEC")
    void noticeHasTheSpecText() {
        assertThat(OwnDocumentsNotice.TEXT).isEqualTo("A mostrar só os documentos criados por si.");
    }

    @Test
    @DisplayName("VS-UI-02: as listas de cotações, encomendas, faturas e vendas do POS mostram o aviso dado pelo servidor")
    void salesListsShowTheNoticeFromTheServer() {
        for (Path list : SALES_LISTS) {
            assertThat(read(list)).as(list.toString()).contains("OwnDocumentsNotice.above(").contains("getDocumentScope");
        }
    }

    @Test
    @DisplayName("VS-UI-02: nenhum ecrã filtra pelo criador; é o servidor que decide")
    void noScreenFiltersByTheCreator() throws IOException {
        Map<String, Long> offenders = new TreeMap<>();
        try (Stream<Path> files = Files.walk(GUI)) {
            files.filter(file -> file.toString().endsWith(".java")).forEach(file -> {
                long found = CREATOR_FILTER.matcher(read(file)).results().count();
                if (found > 0) offenders.put(file.getFileName().toString(), found);
            });
        }
        assertThat(offenders).as("ask the server (OwnDocumentsScope) instead of filtering by the creator").isEmpty();
    }

    @Test
    @DisplayName("VS-UI-02: o próprio harness detecta filtros pelo criador")
    void scannerDetectsCreatorFilters() {
        assertThat(CREATOR_FILTER.matcher("rows.removeIf(o -> !o.createdBy().equals(SignedInUser.username()));").find())
                .isTrue();
        assertThat(CREATOR_FILTER.matcher("String reason = SignedInUser.selfApprovalReason(order.createdBy());").find())
                .isFalse();
        assertThat(CREATOR_FILTER.matcher("model.addRow(o.createdBy());").find()).isFalse();
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
