package mz.multicore.erp.modules.platform.controller;


import jakarta.validation.constraints.Size;
import mz.multicore.erp.modules.platform.dto.CreatePlatformUserRequest;
import mz.multicore.erp.modules.platform.dto.GrantAccessRequest;
import mz.multicore.erp.modules.platform.dto.PlatformUserDTO;
import mz.multicore.erp.modules.platform.dto.UpdatePlatformUserRequest;
import mz.multicore.erp.modules.platform.service.PlatformUserService;
import mz.multicore.erp.modules.users.service.AccountSecurityService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Global user management by the superadmin. Protected by the path /api/platform/**. */
@RestController
@RequestMapping("/api/platform/users")
public class PlatformUserController {

    private final PlatformUserService platformUserService;
    private final AccountSecurityService accountSecurityService;

    public PlatformUserController(PlatformUserService platformUserService, AccountSecurityService accountSecurityService) {
        this.platformUserService = platformUserService;
        this.accountSecurityService = accountSecurityService;
    }

    @PostMapping("/{username}/two-factor/reset")
    public void resetTwoFactor(@PathVariable String username) {
        accountSecurityService.resetTwoFactor(username);
    }

    @GetMapping
    public List<PlatformUserDTO> list() {
        return platformUserService.listUsers();
    }

    @PostMapping
    public PlatformUserDTO create(@Valid @RequestBody CreatePlatformUserRequest request) {
        return platformUserService.createUser(request);
    }

    @PutMapping("/{username}")
    public PlatformUserDTO update(@PathVariable String username, @Valid @RequestBody UpdatePlatformUserRequest request) {
        return platformUserService.updateUser(username, request.name());
    }

    @PatchMapping("/{username}/active")
    public PlatformUserDTO setActive(@PathVariable String username, @RequestBody @Valid ActiveRequest request) {
        return platformUserService.setUserActive(username, request.active());
    }

    @PatchMapping("/{username}/password")
    public void resetPassword(@PathVariable String username, @Valid @RequestBody PasswordRequest request) {
        platformUserService.resetPassword(username, request.password());
    }

    @PostMapping("/{username}/access")
    public PlatformUserDTO grantAccess(@PathVariable String username, @Valid @RequestBody GrantAccessRequest request) {
        return platformUserService.grantAccess(username, request);
    }

    @DeleteMapping("/{username}/access/{companyId}")
    public PlatformUserDTO revokeAccess(@PathVariable String username, @PathVariable Long companyId) {
        return platformUserService.revokeAccess(username, companyId);
    }

    public record ActiveRequest(boolean active) {}

    public record PasswordRequest(@NotBlank @Size(max = 128) String password) {}
}
