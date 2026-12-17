package mz.multicore.erp.modules.platform.dto;

import java.util.List;

/** Global view of a user for the superadmin, with their accesses per company. */
public record PlatformUserDTO(
        Long id,
        String username,
        String name,
        String role,
        boolean active,
        boolean platformAdmin,
        List<CompanyRoleDTO> companies
) {
    public record CompanyRoleDTO(Long companyId, String companyName, String role) {}
}
