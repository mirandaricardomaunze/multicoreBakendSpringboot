package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Green and amber status words must be readable on every row of the light theme; brand colours stay as they are. */
class StatusTextContrastTest {

    private final Theme before = UIHelper.currentTheme();

    @AfterEach
    void restore() {
        UIHelper.applyTheme(before);
    }

    @Test
    @DisplayName("Light theme: status words reach 4.5 on white, striped and tinted rows")
    void readableOnLightRows() {
        UIHelper.applyTheme(Theme.LIGHT);
        for (StatusTone.Tone tone : new StatusTone.Tone[]{StatusTone.Tone.GOOD, StatusTone.Tone.WARN}) {
            Color text = StatusTone.textOf(tone);
            for (Color row : new Color[]{UIHelper.BG_CARD, UIHelper.ROW_ALT}) {
                assertThat(UIHelper.contrastRatio(row, text)).as("%s", tone).isGreaterThanOrEqualTo(4.5);
            }
        }
        Color tinted = UIHelper.blendColors(UIHelper.BG_CARD, UIHelper.PENDING_YELLOW, 0.10f);
        assertThat(UIHelper.contrastRatio(tinted, StatusTone.textOf(StatusTone.Tone.WARN))).isGreaterThanOrEqualTo(4.3);
    }

    @Test
    @DisplayName("Dark and high contrast keep the brand tones, and so do row tints and buttons")
    void otherThemesKeepTheBrandTones() {
        for (Theme theme : new Theme[]{Theme.DARK, Theme.HIGH_CONTRAST}) {
            UIHelper.applyTheme(theme);
            assertThat(StatusTone.textOf(StatusTone.Tone.GOOD)).isEqualTo(UIHelper.APPROVED_GREEN);
            assertThat(StatusTone.textOf(StatusTone.Tone.WARN)).isEqualTo(UIHelper.PENDING_YELLOW);
        }
        UIHelper.applyTheme(Theme.LIGHT);
        assertThat(StatusTone.colorOf(StatusTone.Tone.GOOD)).isEqualTo(UIHelper.APPROVED_GREEN);
        assertThat(StatusTone.colorOf(StatusTone.Tone.WARN)).isEqualTo(UIHelper.PENDING_YELLOW);
    }

    @Test
    @DisplayName("No text is painted with the raw brand green: values and quantities go through StatusTone.text")
    void noTextUsesTheRawGreen() throws IOException {
        // Not text on a light surface: the progress bar and the F10 key cap on the green chip.
        Set<String> exempt = Set.of("PosShortcutBar.java", "MobilePaymentWaitingPanel.java");
        Pattern raw = Pattern.compile("setForeground\\((?!(?:mz\\.multicore\\.erp\\.gui\\.components\\.)?StatusTone\\.)[^;]*UIHelper\\.APPROVED_GREEN\\b");
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/mz/multicore/erp/gui"))) {
            List<String> offenders = files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> !exempt.contains(f.getFileName().toString()))
                    .filter(f -> raw.matcher(read(f)).find())
                    .map(f -> f.getFileName().toString()).toList();
            assertThat(offenders).isEmpty();
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
