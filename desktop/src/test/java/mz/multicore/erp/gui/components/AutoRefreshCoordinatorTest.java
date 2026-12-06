package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JPanel;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class AutoRefreshCoordinatorTest {

    @Test
    void visibleTableWithoutRefreshButtonUsesActiveScreenReload() {
        AtomicInteger reloads = new AtomicInteger();

        AutoRefreshCoordinator.dispatch(List.of(), true, reloads::incrementAndGet);
        AutoRefreshCoordinator.dispatch(List.of(), false, reloads::incrementAndGet);

        assertThat(reloads).hasValue(1);
    }

    @Test
    void registeredRefreshButtonKeepsItsOwnFiltersAndAvoidsFallback() {
        AtomicInteger buttonReloads = new AtomicInteger();
        AtomicInteger fallbackReloads = new AtomicInteger();
        JButton button = new JButton();
        button.addActionListener(event -> buttonReloads.incrementAndGet());

        AutoRefreshCoordinator.dispatch(List.of(button), true, fallbackReloads::incrementAndGet);

        assertThat(buttonReloads).hasValue(1);
        assertThat(fallbackReloads).hasValue(0);
    }

    @Test
    void hiddenFormDoesNotBlockAndVisibleFormDoes() {
        JPanel root = new JPanel();
        DocumentEditorHost form = new DocumentEditorHost("Nova encomenda", new JPanel(), () -> { },
                () -> { }, () -> true);
        root.add(form);

        assertThat(form.getClientProperty(AutoRefreshPolicy.PROTECTED_FORM_PROPERTY)).isEqualTo(Boolean.TRUE);
        assertThat(AutoRefreshCoordinator.containsProtectedForm(root)).isTrue();
        form.setVisible(false);
        assertThat(AutoRefreshCoordinator.containsProtectedForm(root)).isFalse();
    }
}
