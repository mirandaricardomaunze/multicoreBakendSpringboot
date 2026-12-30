package mz.multicore.erp.modules.authorization.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A role a company created from a {@link BuiltInRole} (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.3). It stores every
 * permission it has, not the differences, so a permission added to the base role later is never granted silently.
 */
@Entity
@Table(name = "company_roles", uniqueConstraints = @UniqueConstraint(
        name = "uk_company_roles_company_name", columnNames = {"company_id", "name"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CompanyRole extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false, updatable = false)
    private Company company;

    @Column(name = "name", nullable = false, length = CompanyRoleRules.MAX_NAME_LENGTH)
    private String name;

    /** Where the role started; the matrix marks the differences from it. */
    @Enumerated(EnumType.STRING)
    @Column(name = "base_role", nullable = false, updatable = false, length = 30)
    private BuiltInRole baseRole;

    @Getter(AccessLevel.NONE)
    @ElementCollection
    @CollectionTable(name = "company_role_permissions", joinColumns = @JoinColumn(name = "role_id"))
    @Column(name = "permission_key", nullable = false, length = 80)
    private Set<String> permissionKeys = new HashSet<>();

    public CompanyRole(Company company, BuiltInRole baseRole, String name, Set<Permission> permissions) {
        this.company = company;
        this.baseRole = baseRole;
        redefine(name, permissions);
    }

    public final void redefine(String newName, Set<Permission> newPermissions) {
        this.name = newName;
        Set<String> keys = newPermissions.stream().map(Permission::key).collect(Collectors.toSet());
        permissionKeys.retainAll(keys);
        permissionKeys.addAll(keys);
    }

    /** What the role may do; a stored key that left the catalogue grants nothing. */
    public Set<Permission> permissions() {
        return permissionKeys.stream().map(PermissionCatalog::find).flatMap(Optional::stream)
                .collect(Collectors.toUnmodifiableSet());
    }
}
