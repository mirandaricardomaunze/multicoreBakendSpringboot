package mz.multicore.erp.architecture.version;

import mz.multicore.erp.architecture.security.PermissionGuard;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Which version each company is using — the list to consult <b>before</b> raising the minimum
 * version. Raising it without looking here is deciding blindly who gets blocked.
 *
 * <p>Owned by the platform owner (superadmin): the compatibility decision belongs to whoever operates
 * the server, not to each company.
 */
@RestController
@RequestMapping("/api/platform/client-versions")
public class ClientVersionAdminController {

    private final ClientVersionRegistry registry;
    private final mz.multicore.erp.modules.platform.service.PlatformCompanyService platformCompanyService;

    public ClientVersionAdminController(
            ClientVersionRegistry registry,
            mz.multicore.erp.modules.platform.service.PlatformCompanyService platformCompanyService) {
        this.registry = registry;
        this.platformCompanyService = platformCompanyService;
    }

    /**
     * The company name is resolved here, composing the two services — the version registry lives
     * in {@code architecture} and must not come to know the companies module.
     */
    @GetMapping
    public ResponseEntity<List<ClientVersionUsageDTO>> listUsage() {
        PermissionGuard.requireSuperAdmin("consultar as versões dos clientes");
        java.util.Map<Long, String> names = platformCompanyService.listCompanies().stream()
                .collect(java.util.stream.Collectors.toMap(
                        mz.multicore.erp.modules.platform.dto.PlatformCompanyDTO::id,
                        mz.multicore.erp.modules.platform.dto.PlatformCompanyDTO::name,
                        (a, b) -> a));
        return ResponseEntity.ok(registry.listUsage(names));
    }
}
