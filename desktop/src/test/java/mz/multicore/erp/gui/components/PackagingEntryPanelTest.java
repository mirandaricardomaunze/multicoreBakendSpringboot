package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Campos de entrada por caixas (CADASTRO_POR_CAIXAS_SPEC §6)")
class PackagingEntryPanelTest {

    @Test
    @DisplayName("A quantidade por caixa e o total são calculados a partir das embalagens e das suas unidades")
    void unitsPerBoxAndTotalComeFromThePackages() {
        PackagingEntryPanel panel = new PackagingEntryPanel();
        panel.showComposition(6, 12, 72);
        panel.boxes.setText("10");
        panel.loosePackages.setText("2");
        panel.looseUnits.setText("5");

        assertThat(panel.unitsPerBox.getText()).isEqualTo("72");
        assertThat(panel.totalUnits.getText()).isEqualTo("749");
        assertThat(panel.unitsPerBox.isEditable()).isFalse();
        assertThat(panel.totalUnits.isEditable()).isFalse();
        assertThat(panel.error()).isEmpty();
    }

    @Test
    @DisplayName("Mudar a composição recalcula a quantidade por caixa; uma ficha antiga lê-se como N × 1")
    void changingTheCompositionRecalculates() {
        PackagingEntryPanel panel = new PackagingEntryPanel();
        panel.showComposition(1, 1, 24);
        assertThat(panel.packagesPerBox.getText()).isEqualTo("24");
        assertThat(panel.unitsPerPackage.getText()).isEqualTo("1");

        panel.packagesPerBox.setText("4");
        panel.unitsPerPackage.setText("10");
        panel.boxes.setText("3");

        assertThat(panel.unitsPerBox.getText()).isEqualTo("40");
        assertThat(panel.totalUnits.getText()).isEqualTo("120");
    }

    @Test
    @DisplayName("Cada nível é validado com as mensagens do servidor")
    void everyLevelIsValidated() {
        PackagingEntryPanel panel = new PackagingEntryPanel();
        panel.showComposition(6, 12, 72);
        panel.boxes.setText("1");

        panel.loosePackages.setText("6");
        assertThat(panel.error()).contains("As embalagens soltas devem ser inferiores a uma caixa.");
        panel.loosePackages.setText("0");
        panel.looseUnits.setText("12");
        assertThat(panel.error()).contains("As unidades soltas devem ser inferiores a uma embalagem.");
        panel.looseUnits.setText("0");
        panel.packagesPerBox.setText("0");
        assertThat(panel.error()).contains("As embalagens por caixa devem ser maiores que zero.");
        panel.packagesPerBox.setText("6");
        panel.boxes.setText("0");
        assertThat(panel.error()).contains("Indique uma quantidade maior que zero em caixas, embalagens e/ou unidades.");
    }

    @Test
    @DisplayName("Sem poder alterar artigos, a composição fica só de leitura")
    void compositionCanBeLocked() {
        PackagingEntryPanel panel = new PackagingEntryPanel();
        panel.setCompositionEditable(false);
        assertThat(panel.packagesPerBox.isEditable()).isFalse();
        assertThat(panel.unitsPerPackage.isEditable()).isFalse();
        assertThat(panel.boxes.isEditable()).isTrue();
    }

    @Test
    @DisplayName("Uma quantidade em unidades abre desdobrada em caixas, embalagens e unidades")
    void aTotalOpensSplitIntoBoxes() {
        PackagingEntryPanel panel = new PackagingEntryPanel();
        panel.showComposition(6, 12, 72);
        panel.fill(749);

        assertThat(panel.boxes.getText()).isEqualTo("10");
        assertThat(panel.loosePackages.getText()).isEqualTo("2");
        assertThat(panel.looseUnits.getText()).isEqualTo("5");
        assertThat(panel.totalUnits()).isEqualTo(749);
    }
}
