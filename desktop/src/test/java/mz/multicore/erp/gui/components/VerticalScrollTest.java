package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;

import static org.assertj.core.api.Assertions.assertThat;

class VerticalScrollTest {

    @Test
    @DisplayName("Formulário mais alto que a janela faz scroll; mais baixo enche a altura e a largura")
    void scrollsOnlyWhenTooTall() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JPanel form = new JPanel();
            form.setPreferredSize(new Dimension(300, 600));
            JScrollPane scroll = VerticalScroll.of(form);

            scroll.setSize(800, 400);
            layout(scroll);
            Component view = scroll.getViewport().getView();
            assertThat(view.getHeight()).as("altura do conteúdo numa janela baixa").isEqualTo(600);
            assertThat(scroll.getVerticalScrollBar().isVisible()).isTrue();

            scroll.setSize(800, 900);
            layout(scroll);
            assertThat(view.getHeight()).as("enche a altura numa janela alta").isEqualTo(scroll.getViewport().getHeight());
            assertThat(view.getWidth()).as("enche a largura").isEqualTo(scroll.getViewport().getWidth());
        });
    }

    private static void layout(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) {
            if (child instanceof Container nested) layout(nested);
        }
    }
}
