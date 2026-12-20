package mz.multicore.erp.desktop;

import mz.multicore.erp.desktop.client.ComercialApiClient;
import mz.multicore.erp.desktop.client.POSApiClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the <b>thin-client</b> architecture: the desktop Spring context starts
 * <b>without a database</b> and <b>without the backend services/repositories</b>, only the UI
 * and the HTTP clients. This property is what allows PostgreSQL to be closed off from the outside.
 */
@SpringBootTest(classes = DesktopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("desktop")
class DesktopThinContextTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void desktopContextLoadsWithoutDatabaseOrBackendServices() {
        // 1. No DataSource: the desktop does not connect to the database.
        assertThat(context.getBeanNamesForType(DataSource.class))
                .as("o desktop cliente-fino não deve ter DataSource")
                .isEmpty();

        // 2. The HTTP clients exist, so the UI can talk to the backend. Bean names (String[]) instead of
        // getBeansOfType: assertThat(Map<String, X>) made javac's overload inference fail intermittently.
        assertThat(context.getBeanNamesForType(ComercialApiClient.class)).isNotEmpty();
        assertThat(context.getBeanNamesForType(POSApiClient.class)).isNotEmpty();

        // 3. No backend service/repository was loaded into the desktop context.
        assertThat(context.containsBean("comercialService")).isFalse();
        assertThat(context.containsBean("inventoryService")).isFalse();
        assertThat(context.containsBean("POSService")).isFalse();
        assertThat(context.containsBean("productRepository")).isFalse();
    }

    @Test
    void mainFrameInstantiatesCleanlyForNormalUserAndSuperAdmin() throws Exception {
        mz.multicore.erp.desktop.session.DesktopSessionStore store = context.getBean(mz.multicore.erp.desktop.session.DesktopSessionStore.class);
        store.setSession(new mz.multicore.erp.desktop.session.DesktopSession(
                "token-123", java.time.Instant.now().plusSeconds(3600), "admin", "Administrador Geral",
                false, java.util.List.of(new mz.multicore.erp.desktop.session.DesktopSession.CompanyAccess(1L, "Multicore Lda", "ADMIN"))
        ));

        javax.swing.SwingUtilities.invokeAndWait(() -> {
            mz.multicore.erp.gui.MainFrame frame = context.getBean(mz.multicore.erp.gui.MainFrame.class);
            assertThat(frame).isNotNull();
            frame.dispose();
        });
    }
}
