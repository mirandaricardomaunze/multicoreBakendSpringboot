package mz.multicore.erp.gui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every module of the main window has the same outer padding (Spacing.moduleRoot, as Vendas). The live gallery showed
 * the tab strip starting at 97, 104, 112, 117 or 133 px depending on the module, so it jumped when changing module.
 * See docs/ECRA_CAMINHO_E_MENU_SPEC.md (ECR-12).
 */
class ModuleRootPaddingHarnessTest {

    @Test
    void ecr12_todosOsModulosUsamAMesmaMargem() throws IOException {
        List<String> screens = new ArrayList<>(ScreenFactory.MAIN_SCREENS);
        screens.add("NotificationsPanel");
        List<String> violations = new ArrayList<>();
        for (String screen : screens) {
            Path file = Path.of("src/main/java/mz/multicore/erp/gui/" + screen.replace('.', '/') + ".java");
            String source = Files.readString(file);
            if (!source.contains("Spacing.moduleRoot()")) violations.add(screen);
        }
        assertThat(violations).as("usar setBorder(Spacing.moduleRoot()) na raiz do módulo").isEmpty();
    }
}
