package mz.multicore.erp.modules.users.model;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Entity
@Table(name = "app_users")
@Getter
@Setter
public class AppUser extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "username", nullable = false, unique = true)
    private String username;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "password", nullable = false)
    private String password;

    @Column(name = "role", nullable = false)
    private String role; // EMPLOYEE, SELLER, MANAGER, ADMIN

    @Column(name = "active")
    private boolean active = true;

    @Column(name = "manager_pin_hash")
    private String managerPinHash;

    @Column(name = "email")
    private String email;

    /** Platform role (superadmin), orthogonal to the per-company roles. Manages all companies. */
    @Column(name = "platform_admin", nullable = false)
    private boolean platformAdmin = false;

    /** A senha foi definida por outra pessoa: o titular tem de a trocar antes de usar o sistema. */
    @Column(name = "password_change_required", nullable = false, columnDefinition = "boolean default false not null")
    private boolean passwordChangeRequired = false;

    /** Encrypted TOTP secret; null while two-factor authentication is not configured. */
    @Column(name = "totp_secret", length = 255)
    private String totpSecret;

    /** Last accepted TOTP time step. Only changes through the repository's atomic update. */
    @Column(name = "last_totp_step", updatable = false)
    private Long lastTotpStep;

    @OneToMany(mappedBy = "user", fetch = FetchType.EAGER, cascade = jakarta.persistence.CascadeType.ALL,
            orphanRemoval = true)
    private Set<AppUserCompanyAccess> companyAccesses = new LinkedHashSet<>();

    public boolean hasCompany(Long companyId) {
        return companyId != null && companyAccesses.stream()
                .anyMatch(access -> companyId.equals(access.getCompany().getId()));
    }

    public String getRoleForCompany(Long companyId) {
        return findCompanyAccess(companyId)
                .map(AppUserCompanyAccess::getRole)
                .orElse(role);
    }

    /** The company's own role that decides what the user may do there; empty with a base role. */
    public Optional<Long> findCompanyRoleId(Long companyId) {
        return findCompanyAccess(companyId).map(AppUserCompanyAccess::getCompanyRoleId);
    }

    /** See {@link AppUserCompanyAccess#mayAuthoriseOthers()}. */
    public boolean mayAuthoriseOthersIn(Long companyId) {
        return findCompanyAccess(companyId).map(AppUserCompanyAccess::mayAuthoriseOthers)
                .orElseGet(() -> UserRole.isManagement(role));
    }

    public void grantCompany(Company company, String companyRole) {
        String normalizedRole = UserRole.normalize(companyRole);
        companyAccesses.stream()
                .filter(access -> company.getId() != null && company.getId().equals(access.getCompany().getId()))
                .findFirst()
                .ifPresentOrElse(
                        access -> access.setRole(normalizedRole),
                        () -> companyAccesses.add(new AppUserCompanyAccess(this, company, normalizedRole))
                );
    }

    /** Removes access to a company (orphanRemoval handles the deletion). Returns whether anything was removed. */
    public boolean revokeCompany(Long companyId) {
        return companyAccesses.removeIf(access -> companyId != null
                && companyId.equals(access.getCompany().getId()));
    }

    public Set<Company> getCompanies() {
        return companyAccesses.stream()
                .map(AppUserCompanyAccess::getCompany)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public Optional<AppUserCompanyAccess> findCompanyAccess(Long companyId) {
        return companyAccesses.stream()
                .filter(access -> companyId != null && companyId.equals(access.getCompany().getId()))
                .findFirst();
    }
}
