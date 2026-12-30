package mz.multicore.erp.modules.authorization.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;
import mz.multicore.erp.modules.authorization.dto.CreateCompanyRoleRequest;
import mz.multicore.erp.modules.authorization.dto.UpdateCompanyRoleRequest;
import mz.multicore.erp.modules.authorization.model.BuiltInRole;
import mz.multicore.erp.modules.authorization.model.CompanyRole;
import mz.multicore.erp.modules.authorization.model.CompanyRoleRules;
import mz.multicore.erp.modules.authorization.model.Permission;
import mz.multicore.erp.modules.authorization.repository.CompanyRoleRepository;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Roles of the active company (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.3), managed only by the administrator. Base
 * roles are listed but have no id, so there is no way to change them.
 */
@Service
public class CompanyRoleService {

    private final CompanyRoleRepository repository;
    private final CompanyLookup companyLookup;
    private final CompanyRoleUsage usage;
    private final CompanyRoleAudit audit;

    public CompanyRoleService(CompanyRoleRepository repository, CompanyLookup companyLookup,
                              CompanyRoleUsage usage, CompanyRoleAudit audit) {
        this.repository = repository;
        this.companyLookup = companyLookup;
        this.usage = usage;
        this.audit = audit;
    }

    /** Base roles from the least to the most powerful, then the company's own by name. */
    @Transactional(readOnly = true)
    public List<CompanyRoleDTO> list() {
        PermissionGuard.requireAdmin("consultar os perfis");
        Long companyId = CurrentUserContext.requireCurrentCompanyId();
        return Stream.concat(
                Arrays.stream(BuiltInRole.values()).map(CompanyRoleMapper::toDTO),
                repository.findByCompanyIdOrderByName(companyId).stream().map(CompanyRoleMapper::toDTO)).toList();
    }

    @Transactional
    public CompanyRoleDTO create(CreateCompanyRoleRequest request) {
        PermissionGuard.requireAdmin("criar perfis");
        Long companyId = CurrentUserContext.requireCurrentCompanyId();
        String name = CompanyRoleRules.requireName(request.name());
        BuiltInRole baseRole = CompanyRoleRules.requireBaseRole(request.baseRole());
        Set<Permission> permissions = request.permissions() == null
                ? baseRole.permissions() : CompanyRoleRules.requirePermissions(request.permissions());
        requireFreeName(companyId, name, null);

        CompanyRole role = repository.save(new CompanyRole(
                companyLookup.reference(companyId), baseRole, name, permissions));
        audit.created(role);
        return CompanyRoleMapper.toDTO(role);
    }

    @Transactional
    public CompanyRoleDTO update(Long id, UpdateCompanyRoleRequest request) {
        PermissionGuard.requireAdmin("alterar perfis");
        Long companyId = CurrentUserContext.requireCurrentCompanyId();
        CompanyRole role = requireRole(id, companyId);
        String name = CompanyRoleRules.requireName(request.name());
        Set<Permission> permissions = CompanyRoleRules.requirePermissions(request.permissions());
        requireFreeName(companyId, name, id);

        String oldName = role.getName();
        Set<Permission> oldPermissions = role.permissions();
        role.redefine(name, permissions);
        audit.updated(oldName, oldPermissions, role);
        return CompanyRoleMapper.toDTO(repository.save(role));
    }

    @Transactional
    public void delete(Long id) {
        PermissionGuard.requireAdmin("apagar perfis");
        CompanyRole role = requireRole(id, CurrentUserContext.requireCurrentCompanyId());
        CompanyRoleRules.requireUnused(role.getName(), usage.countUsers(id));
        audit.deleted(role);
        repository.delete(role);
    }

    private CompanyRole requireRole(Long id, Long companyId) {
        return repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(CompanyRoleRules::notFound);
    }

    /** @param ownId the role being renamed, which may keep its name; null for a new role */
    private void requireFreeName(Long companyId, String name, Long ownId) {
        repository.findFirstByCompanyIdAndNameIgnoreCase(companyId, name)
                .filter(existing -> !existing.getId().equals(ownId))
                .ifPresent(existing -> {
                    throw CompanyRoleRules.nameInUse(name);
                });
    }
}
