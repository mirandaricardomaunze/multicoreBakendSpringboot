package mz.multicore.erp.modules.authorization.service;

import mz.multicore.erp.modules.audit.service.AuditTrail;
import mz.multicore.erp.modules.authorization.model.CompanyRole;
import mz.multicore.erp.modules.authorization.model.Permission;
import mz.multicore.erp.modules.authorization.model.RoleChangeDescription;
import org.springframework.stereotype.Component;

import java.util.Set;

/** Records who created, changed or deleted a company's own role (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.5). */
@Component
public class CompanyRoleAudit {

    private final AuditTrail auditTrail;

    public CompanyRoleAudit(AuditTrail auditTrail) {
        this.auditTrail = auditTrail;
    }

    /** The permissions recorded are the differences from the base role. */
    void created(CompanyRole role) {
        log("COMPANY_ROLE_CREATE", "Criado o perfil \"" + role.getName() + "\" a partir de "
                + role.getBaseRole().label() + ".", role.getBaseRole().permissions(), role.permissions());
    }

    /** Saving a role as it was is not a change and leaves no entry. */
    void updated(String oldName, Set<Permission> oldPermissions, CompanyRole role) {
        boolean renamed = !oldName.equals(role.getName());
        if (renamed || !oldPermissions.equals(role.permissions())) {
            log("COMPANY_ROLE_UPDATE", "Alterado o perfil \"" + role.getName() + "\""
                    + (renamed ? ", antes \"" + oldName + "\"." : "."), oldPermissions, role.permissions());
        }
    }

    /** Keeps what the role allowed, as differences from the base role, because the role itself is gone. */
    void deleted(CompanyRole role) {
        log("COMPANY_ROLE_DELETE", "Apagado o perfil \"" + role.getName() + "\", criado a partir de "
                + role.getBaseRole().label() + ".", role.getBaseRole().permissions(), role.permissions());
    }

    private void log(String action, String headline, Set<Permission> before, Set<Permission> after) {
        RoleChangeDescription.of(headline, before, after).forEach(entry -> auditTrail.logCurrent(action, entry));
    }
}
