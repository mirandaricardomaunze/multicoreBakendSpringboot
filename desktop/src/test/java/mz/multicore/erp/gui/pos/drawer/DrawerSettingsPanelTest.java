package mz.multicore.erp.gui.pos.drawer;

import mz.multicore.erp.desktop.config.DesktopLocalSettings.DrawerSettings;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** See docs/GAVETA_DINHEIRO_SPEC.md. */
class DrawerSettingsPanelTest {

    @Test
    void enabledDrawerNeedsAPrinter() {
        assertThat(DrawerSettingsPanel.missingPrinter(new DrawerSettings(true, " ", 0))).isTrue();
        assertThat(DrawerSettingsPanel.missingPrinter(new DrawerSettings(true, "EPSON TM-T20", 0))).isFalse();
        assertThat(DrawerSettingsPanel.missingPrinter(new DrawerSettings(false, "", 0))).isFalse();
    }
}
