package mz.multicore.erp.modules.users.controller;


import jakarta.validation.constraints.Size;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.users.dto.AppUserDTO;
import mz.multicore.erp.modules.users.model.AppUser;
import mz.multicore.erp.modules.users.service.AppUserService;
import mz.multicore.erp.modules.users.service.CompanyRoleAssignmentService;
import mz.multicore.erp.modules.users.dto.UserSecurityRequestsDTOs;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Management of the active company's users (ADMIN). Authorisation/scope is handled in
 * {@code AppUserService} (requireAdmin + the context's company); here we only map to DTOs.
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final AppUserService appUserService;
    private final CompanyRoleAssignmentService companyRoleAssignment;
    private final mz.multicore.erp.architecture.security.ClientIpResolver clientIpResolver;

    public UserController(AppUserService appUserService, CompanyRoleAssignmentService companyRoleAssignment,
                          mz.multicore.erp.architecture.security.ClientIpResolver clientIpResolver) {
        this.appUserService = appUserService;
        this.companyRoleAssignment = companyRoleAssignment;
        this.clientIpResolver = clientIpResolver;
    }

    @GetMapping
    public List<AppUserDTO> list() {
        return appUserService.getAllUsers().stream().map(UserController::toDto).toList();
    }

    @PostMapping
    public AppUserDTO create(@RequestBody @Valid CreateUserRequest request) {
        return toDto(appUserService.createUser(request.username(), request.name(), request.password(), request.role()));
    }

    @PutMapping("/{username}/name")
    public AppUserDTO updateName(@PathVariable String username, @RequestBody @Valid NameRequest request) {
        return toDto(appUserService.updateUserName(username, request.name()));
    }

    @PatchMapping("/{username}/role")
    public AppUserDTO updateRole(@PathVariable String username, @RequestBody @Valid RoleRequest request) {
        return toDto(appUserService.updateCompanyRole(username, request.role()));
    }

    @PatchMapping("/{username}/company-role")
    public AppUserDTO assignCompanyRole(@PathVariable String username, @RequestBody @Valid CompanyRoleRequest request) {
        return toDto(companyRoleAssignment.assign(username, request.companyRoleId()));
    }

    @PostMapping("/{username}/pin")
    public void setManagerPin(@PathVariable String username, @RequestBody @Valid UserSecurityRequestsDTOs.SetManagerPinRequest request) {
        appUserService.setManagerPin(username, request.pin());
    }

    @PostMapping("/verify-pin")
    public UserSecurityRequestsDTOs.VerifyManagerPinResponse verifyManagerPin(
            @RequestBody @Valid UserSecurityRequestsDTOs.VerifyManagerPinRequest request,
            jakarta.servlet.http.HttpServletRequest httpRequest) {
        String clientIp = clientIpResolver.resolve(httpRequest);
        return appUserService.verifyManagerPin(request.pin(), clientIp);
    }

    @PostMapping("/{username}/reset-password")
    public void resetPassword(@PathVariable String username, @RequestBody @Valid UserSecurityRequestsDTOs.ResetUserPasswordRequest request) {
        appUserService.resetPassword(username, request.newPassword());
    }

    @PatchMapping("/{username}/status")
    public AppUserDTO toggleStatus(@PathVariable String username, @RequestBody @Valid UserSecurityRequestsDTOs.ToggleUserStatusRequest request) {
        return toDto(appUserService.toggleUserStatus(username, request.active()));
    }

    private static AppUserDTO toDto(AppUser u) {
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        String role = companyId != null ? u.getRoleForCompany(companyId) : u.getRole();
        boolean hasPin = u.getManagerPinHash() != null && !u.getManagerPinHash().isBlank();
        return new AppUserDTO(u.getId(), u.getUsername(), u.getName(), role, u.isActive(), hasPin, u.getEmail(),
                u.findCompanyRoleId(companyId).orElse(null));
    }

    public record CreateUserRequest(@NotBlank @Size(max = 255) String username, @NotBlank @Size(max = 255) String name,
                                    @NotBlank @Size(max = 128) String password, @NotBlank @Size(max = 255) String role) {}

    public record NameRequest(@NotBlank @Size(max = 255) String name) {}

    public record CompanyRoleRequest(@NotNull(message = "Escolha o perfil.") Long companyRoleId) {}

    public record RoleRequest(@NotBlank @Size(max = 255) String role) {}
}
