package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Every text button gets an icon from its action verb (WEB_UI_CONSISTENCY_SPEC §6 UI-12, desktop side). */
class ButtonIconDefaultsHarnessTest {

    @Test
    @DisplayName("BI-01: o ícone vem da primeira palavra, sem acentos nem maiúsculas")
    void iconFromFirstWord() {
        assertEquals("fas-print", ButtonIconDefaults.iconFor("Imprimir fatura"));
        assertEquals("fas-eye", ButtonIconDefaults.iconFor("Pré-visualizar"));
        assertEquals("fas-sync-alt", ButtonIconDefaults.iconFor("  ACTUALIZAR lista"));
        assertEquals("fas-plus", ButtonIconDefaults.iconFor("Lançar movimento"));
    }

    @Test
    @DisplayName("BI-02: valores e botões só com ícone não recebem ícone")
    void valuesStayPlain() {
        assertNull(ButtonIconDefaults.iconFor("Hoje"));
        assertNull(ButtonIconDefaults.iconFor("7"));
        assertNull(ButtonIconDefaults.iconFor(""));
        assertNull(ButtonIconDefaults.iconFor(null));
        assertNull(ButtonIconDefaults.iconFor("<html><b>Nome</b></html>"));
    }

    @Test
    @DisplayName("BI-03: todos os códigos do vocabulário existem no FontAwesome 5 Solid")
    void everyCodeExists() {
        Set<String> font = Arrays.stream(FontAwesomeSolid.values()).map(FontAwesomeSolid::getDescription).collect(Collectors.toSet());
        for (String code : ButtonIconDefaults.codes()) assertTrue(font.contains(code), "ícone inexistente: " + code);
    }

    @Test
    @DisplayName("BI-04: ícone dado pelo ecrã não é substituído; sem ícone, ganha o da acção ao ser mostrado")
    void screenIconWins() {
        ModernButton plain = new ModernButton("Guardar");
        plain.addNotify();
        assertNotNull(plain.getIcon());

        ModernButton custom = new ModernButton("Guardar");
        javax.swing.Icon mine = UIHelper.icon("fas-cloud", 14);
        custom.setIcon(mine);
        custom.addNotify();
        assertSame(mine, custom.getIcon());

        ModernButton off = new ModernButton("Guardar");
        off.putClientProperty(ButtonIconDefaults.NO_AUTO_ICON, Boolean.TRUE);
        off.addNotify();
        assertNull(off.getIcon());
    }
}
