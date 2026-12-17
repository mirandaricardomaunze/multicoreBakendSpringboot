package mz.multicore.erp.modules.users.dto;

/** Read view of a user for the UI (without password). */
public record AppUserDTO(
        Long id,
        String username,
        String name,
        String role,
        boolean active,
        boolean hasManagerPin,
        String email
) {
    public AppUserDTO(Long id, String username, String name, String role, boolean active) {
        this(id, username, name, role, active, false, null);
    }
}
