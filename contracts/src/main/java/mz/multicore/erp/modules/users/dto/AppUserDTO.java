package mz.multicore.erp.modules.users.dto;

/**
 * Read view of a user for the UI (without password).
 *
 * @param role          base role in the active company; for a user with a company role, the one it started from
 * @param companyRoleId the company's own role that decides what the user may do; null with a base role
 */
public record AppUserDTO(
        Long id,
        String username,
        String name,
        String role,
        boolean active,
        boolean hasManagerPin,
        String email,
        Long companyRoleId
) {
    public AppUserDTO(Long id, String username, String name, String role, boolean active, boolean hasManagerPin,
                      String email) {
        this(id, username, name, role, active, hasManagerPin, email, null);
    }

    public AppUserDTO(Long id, String username, String name, String role, boolean active) {
        this(id, username, name, role, active, false, null);
    }
}
