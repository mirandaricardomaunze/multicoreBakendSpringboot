package mz.multicore.erp.modules.users.model;

import mz.multicore.erp.modules.company.model.Company;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "app_user_companies")
@Getter
@Setter
@NoArgsConstructor
public class AppUserCompanyAccess {

    @EmbeddedId
    private AppUserCompanyAccessId id = new AppUserCompanyAccessId();

    @MapsId("userId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @MapsId("companyId")
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "role", nullable = false, length = 30)
    private String role;

    /** The company's own role that decides what the user may do; null when it is the base role in {@link #role}. */
    @Setter(AccessLevel.NONE)
    @Column(name = "company_role_id")
    private Long companyRoleId;

    public AppUserCompanyAccess(AppUser user, Company company, String role) {
        this.user = user;
        this.company = company;
        this.role = role;
    }

    /** Gives a base role, which replaces any own role the user had. */
    public void setRole(String role) {
        assignRole(role, null);
    }

    /** @param baseRole where the own role started, never the administrator */
    public void assignRole(String baseRole, Long ownRoleId) {
        this.role = baseRole;
        this.companyRoleId = ownRoleId;
    }

    /** Whether this user's PIN or password authorises a request of somebody else: only the base roles of management. */
    public boolean mayAuthoriseOthers() {
        return companyRoleId == null && UserRole.isManagement(role);
    }
}
