package mz.multicore.erp.gui;

import mz.multicore.erp.gui.components.Theme;
import mz.multicore.erp.gui.components.UIHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;

import static org.assertj.core.api.Assertions.assertThat;

/** The login opens in the saved theme: its card was always white, so light text vanished on it. */
class LoginThemeContrastTest {

    @AfterEach
    void restoreTheme() throws Exception {
        SwingUtilities.invokeAndWait(() -> UIHelper.applyTheme(Theme.LIGHT));
    }

    @Test
    @DisplayName("Login texts and typed text are readable in the three themes")
    void readableInEveryTheme() throws Exception {
        for (Theme theme : new Theme[]{Theme.LIGHT, Theme.DARK, Theme.HIGH_CONTRAST}) {
            SwingUtilities.invokeAndWait(() -> {
                UIHelper.applyTheme(theme);
                LoginCredentialsCard card = new LoginCredentialsCard(() -> { }, () -> { });
                Color surface = card.getCard().getBackground();
                assertReadable(card.getCard(), surface, theme);
                assertThat(UIHelper.contrastRatio(card.getUsernameField().getForeground(), card.getUsernameField().getBackground()))
                        .as("typed text, " + theme.id).isGreaterThanOrEqualTo(4.5);
            });
        }
    }

    @Test
    @DisplayName("In high contrast a green button gets dark text; the other themes keep the brand's white")
    void greenButtonText() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            UIHelper.applyTheme(Theme.HIGH_CONTRAST);
            assertThat(UIHelper.contrastRatio(UIHelper.readableTextOn(UIHelper.APPROVED_GREEN), UIHelper.APPROVED_GREEN))
                    .isGreaterThanOrEqualTo(4.5);
            UIHelper.applyTheme(Theme.LIGHT);
            assertThat(UIHelper.readableTextOn(UIHelper.APPROVED_GREEN)).isEqualTo(Color.WHITE);
        });
    }

    private static void assertReadable(Container root, Color surface, Theme theme) {
        for (Component c : root.getComponents()) {
            if (c instanceof JLabel label && label.getText() != null && !label.getText().isBlank()) {
                assertThat(UIHelper.contrastRatio(label.getForeground(), surface))
                        .as(label.getText() + ", " + theme.id).isGreaterThanOrEqualTo(3.0);
            }
            if (c instanceof Container inner) assertReadable(inner, surface, theme);
        }
    }
}
