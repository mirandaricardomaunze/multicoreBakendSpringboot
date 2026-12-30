package mz.multicore.erp.desktop.client;

import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;
import mz.multicore.erp.modules.authorization.dto.CreateCompanyRoleRequest;
import mz.multicore.erp.modules.authorization.dto.PermissionMatrixDTO;
import mz.multicore.erp.modules.authorization.dto.UpdateCompanyRoleRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

/** HTTP client for the roles of the active company ({@code /api/company-roles}), managed only by the administrator. */
@Component
@Profile("desktop")
public class CompanyRoleApiClient {

    private static final String BASE = "/api/company-roles";

    private final DesktopClientFactory clientFactory;

    public CompanyRoleApiClient(DesktopClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    /** The base roles, without id, and the company's own. */
    public List<CompanyRoleDTO> list() {
        return clientFactory.authenticatedClient().getList(BASE, CompanyRoleDTO.class);
    }

    public PermissionMatrixDTO matrix() {
        return clientFactory.authenticatedClient().get(BASE + "/matrix", PermissionMatrixDTO.class);
    }

    public CompanyRoleDTO create(CreateCompanyRoleRequest request) {
        return clientFactory.authenticatedClient().post(BASE, request, CompanyRoleDTO.class);
    }

    public CompanyRoleDTO update(Long id, UpdateCompanyRoleRequest request) {
        return clientFactory.authenticatedClient().put(BASE + "/" + id, request, CompanyRoleDTO.class);
    }

    public void delete(Long id) {
        clientFactory.authenticatedClient().delete(BASE + "/" + id);
    }
}
