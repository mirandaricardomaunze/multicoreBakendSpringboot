package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Only the main action of a screen is solid green; every other button is born outline, and destructive ones
 * outline with red text (TABELAS_CONSISTENCIA_SPEC rule 10). Outside a tableCardTop the factories used to give solid
 * blue "Actualizar" / "Recalcular" and a solid red "Cancelar Meta" (live gallery, 2026-11-29).
 */
class ButtonFactoryOutlineHarnessTest {

    @Test
    void secundariosNascemDeContorno() {
        assertThat(ButtonStyles.isOutline(UIHelper.createSecondaryButton("Recalcular"))).isTrue();
        assertThat(ButtonStyles.isOutline(UIHelper.createRefreshButton(() -> { }))).isTrue();
        assertThat(ButtonStyles.isOutline(UIHelper.createActionMenuButton("Documentos"))).isTrue();
    }

    @Test
    void destrutivosNascemDeContornoVermelho() {
        ModernButton cancel = UIHelper.createDangerButton("Cancelar Meta");
        assertThat(ButtonStyles.isOutline(cancel)).isTrue();
        assertThat(cancel.getClientProperty(ModernButtonPainter.DANGER)).isEqualTo(Boolean.TRUE);
    }
}
