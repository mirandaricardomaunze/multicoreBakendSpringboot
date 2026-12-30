package mz.multicore.erp.modules.authorization.controller;

import jakarta.validation.Valid;
import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;
import mz.multicore.erp.modules.authorization.dto.CreateCompanyRoleRequest;
import mz.multicore.erp.modules.authorization.dto.PermissionMatrixDTO;
import mz.multicore.erp.modules.authorization.dto.UpdateCompanyRoleRequest;
import mz.multicore.erp.modules.authorization.service.CompanyRoleService;
import mz.multicore.erp.modules.authorization.service.PermissionMatrixService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Roles of the active company (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.6): ADMIN only, by {@code ApiRolePolicy} and
 * the Service guards. Assigning a role to a user belongs to the users module.
 */
@RestController
@RequestMapping("/api/company-roles")
public class CompanyRoleController {

    private final CompanyRoleService companyRoleService;
    private final PermissionMatrixService permissionMatrixService;

    public CompanyRoleController(CompanyRoleService companyRoleService,
                                 PermissionMatrixService permissionMatrixService) {
        this.companyRoleService = companyRoleService;
        this.permissionMatrixService = permissionMatrixService;
    }

    @GetMapping
    public List<CompanyRoleDTO> list() {
        return companyRoleService.list();
    }

    @GetMapping("/matrix")
    public PermissionMatrixDTO matrix() {
        return permissionMatrixService.describe();
    }

    @PostMapping
    public ResponseEntity<CompanyRoleDTO> create(@RequestBody @Valid CreateCompanyRoleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(companyRoleService.create(request));
    }

    @PutMapping("/{id}")
    public CompanyRoleDTO update(@PathVariable Long id, @RequestBody @Valid UpdateCompanyRoleRequest request) {
        return companyRoleService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        companyRoleService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
