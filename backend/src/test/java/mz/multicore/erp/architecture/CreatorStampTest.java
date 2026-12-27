package mz.multicore.erp.architecture;

import mz.multicore.erp.architecture.security.CreatorStamp;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SD-01 (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §3.1): a record created inside an authenticated request keeps the
 * real user as its creator; {@code SYSTEM} is only used when no user is present.
 */
class CreatorStampTest {

    private static final Path MODULES = Path.of("src/main/java/mz/multicore/erp/modules");

    /** Services that run on user requests and used to force {@code SYSTEM} as the creator. */
    private static final List<String> USER_REQUEST_SERVICES = List.of(
            "comercial/service/ComercialClientAndCreditService.java",
            "comercial/service/ComercialProductCatalogService.java",
            "comercial/service/ProductCategoryService.java",
            "documents/service/DocumentConfigService.java",
            "fiscal/service/CompanyTaxRateBootstrap.java",
            "fiscal/service/TaxRateService.java",
            "fiscal/service/WithholdingService.java",
            "inventory/service/WarehouseLifecycleService.java",
            "performance/service/SalesGoalBonusPayrollService.java",
            "pos/service/PosCheckoutAndPaymentService.java",
            "purchases/service/SupplierManagementService.java");

    private static final class SampleEntity extends BaseEntity {
        void persist() {
            onCreate();
        }
    }

    @AfterEach
    void clearContext() {
        CurrentUserContext.clear();
    }

    @Test
    void authenticatedRequestStampsTheRealUser() {
        CurrentUserContext.setCurrentUser("maria.gestora", "MANAGER");

        assertThat(persistedCreator()).isEqualTo("maria.gestora");
    }

    @Test
    void withoutUserTheCreatorIsSystem() {
        assertThat(persistedCreator()).isEqualTo(CreatorStamp.SYSTEM);
    }

    @Test
    void automatedWorkRunsAsSystem() {
        String creator = CurrentUserContext.runAsSystem(CreatorStampTest::persistedCreator);

        assertThat(creator).isEqualTo(CreatorStamp.SYSTEM);
    }

    @Test
    void blankUsernameFallsBackToSystem() {
        CurrentUserContext.setCurrentUser("  ", "MANAGER");

        assertThat(persistedCreator()).isEqualTo(CreatorStamp.SYSTEM);
    }

    @Test
    void explicitCreatorIsKept() {
        CurrentUserContext.setCurrentUser("maria.gestora", "MANAGER");
        SampleEntity entity = new SampleEntity();
        entity.setCreatedBy("api-key:loja");

        entity.persist();

        assertThat(entity.getCreatedBy()).isEqualTo("api-key:loja");
    }

    @Test
    void userRequestServicesNoLongerForceSystemAsCreator() throws IOException {
        for (String relative : USER_REQUEST_SERVICES) {
            String source = Files.readString(MODULES.resolve(relative));
            assertThat(source)
                    .as("%s must let BaseEntity stamp the real creator", relative)
                    .doesNotContain("setCreatedBy(\"SYSTEM\")");
        }
    }

    private static String persistedCreator() {
        SampleEntity entity = new SampleEntity();
        entity.persist();
        return entity.getCreatedBy();
    }
}
