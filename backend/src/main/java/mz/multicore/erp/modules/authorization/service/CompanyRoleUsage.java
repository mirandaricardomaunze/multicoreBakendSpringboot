package mz.multicore.erp.modules.authorization.service;

/** Port to whoever assigns the roles, so that this module does not depend on the users module. */
public interface CompanyRoleUsage {

    /** Users with this role, including the inactive ones. */
    long countUsers(Long companyRoleId);
}
