package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotesAreaTest {

    @Test
    @DisplayName("NA-01: observações com 3 linhas, quebra por palavra e altura que não encolhe")
    void notesKeepTheirHeight() {
        JTextArea area = new JTextArea();
        JScrollPane scroll = NotesArea.wrap(area);

        assertEquals(NotesArea.DEFAULT_ROWS, area.getRows());
        assertTrue(area.getLineWrap() && area.getWrapStyleWord(), "quebra de linha por palavra");
        int lineHeight = area.getFontMetrics(area.getFont()).getHeight();
        assertTrue(scroll.getMinimumSize().height >= lineHeight * NotesArea.DEFAULT_ROWS,
                "o mínimo guarda as 3 linhas: num GridBag apertado não fica uma barra fina");
        assertEquals(UIHelper.FIELD_BG, area.getBackground(), "mesmo fundo dos outros campos");
    }

    /**
     * Ecrãs só de leitura (contratos, dossiês, respostas da IA, histórico de tickets) que mostram texto longo a
     * encher o espaço; não são campos de observações. Um campo novo de escrita usa {@link NotesArea}.
     */
    private static final Set<String> READ_ONLY_TEXT = Set.of(
            "AboutDialogTabBuilder.java", "AiAnalysisView.java", "AiDocumentComparisonDialog.java",
            "AiOperationalDraftsView.java", "ApprovalDetailsDialog.java", "ApprovalDocumentDetailsView.java",
            "CompanyFormFields.java", "ConfigSupportTicketDialog.java", "ForensicAnomalyDetailsDialog.java",
            "LicenseAcceptanceDialog.java", "PlatformSupportTicketsView.java", "ResponsiveSupport.java",
            "UiTextInputSupport.java", "NotesArea.java");

    @Test
    @DisplayName("NA-02: nenhum campo de observações montado à mão fora do NotesArea")
    void noHandBuiltNotesFields() throws IOException {
        List<String> offenders;
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/mz/multicore/erp/gui"))) {
            offenders = files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> !READ_ONLY_TEXT.contains(f.getFileName().toString()))
                    .filter(f -> {
                        try { return Files.readString(f).contains("setWrapStyleWord(true)"); }
                        catch (IOException e) { throw new UncheckedIOException(e); }
                    })
                    .map(f -> f.getFileName().toString())
                    .toList();
        }
        assertTrue(offenders.isEmpty(), "use NotesArea.wrap(area) em: " + offenders);
    }
}
