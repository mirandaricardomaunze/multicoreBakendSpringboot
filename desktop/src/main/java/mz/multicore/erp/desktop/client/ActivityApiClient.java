package mz.multicore.erp.desktop.client;

import mz.multicore.erp.modules.activity.dto.ActivityCatalogDTO;
import mz.multicore.erp.modules.activity.dto.CompanyActivityDTO;
import mz.multicore.erp.modules.activity.dto.UpdateCompanyActivityRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

/** HTTP client for the company activity profile ({@code /api/activity}, SA-C01). */
@Component
@Profile("desktop")
public class ActivityApiClient {

    private final DesktopClientFactory clientFactory;

    public ActivityApiClient(DesktopClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    public ActivityCatalogDTO catalog() {
        return clientFactory.authenticatedClient().get("/api/activity/catalog", ActivityCatalogDTO.class);
    }

    public CompanyActivityDTO company(Long companyId) {
        return clientFactory.authenticatedClient().get("/api/activity/company?companyId=" + companyId,
                CompanyActivityDTO.class);
    }

    /** Codes of the optional menu modules that already hold records of the company. */
    public List<String> modulesInUse(Long companyId) {
        return List.of(clientFactory.authenticatedClient().get("/api/activity/modules-in-use?companyId=" + companyId,
                String[].class));
    }

    /** {@code hiddenModules} null keeps the stored choice of menu modules. */
    public CompanyActivityDTO update(Long companyId, List<String> profiles, List<String> hiddenModules) {
        return clientFactory.authenticatedClient().put("/api/activity/company",
                new UpdateCompanyActivityRequest(companyId, profiles, hiddenModules), CompanyActivityDTO.class);
    }
}
