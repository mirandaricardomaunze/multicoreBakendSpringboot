package mz.multicore.erp.modules.users.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.users.model.AppUser;
import mz.multicore.erp.modules.users.repository.AppUserCompanyAccessRepository;
import mz.multicore.erp.modules.users.repository.AppUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Read port for users and their company accesses, for the other modules
 * (docs/MODULE_DECOUPLING_SPEC.md §2). It is the only point through which a foreign module reads {@link AppUser};
 * writes go through {@link AppUserCommandService}. The entities returned are only for JPA relations
 * inside the backend and never leave for a Controller.
 */
@Service
@Transactional(readOnly = true)
public class AppUserLookup {

    static final String NOT_FOUND = "Utilizador não encontrado.";

    private final AppUserRepository userRepository;
    private final AppUserCompanyAccessRepository accessRepository;

    public AppUserLookup(AppUserRepository userRepository, AppUserCompanyAccessRepository accessRepository) {
        this.userRepository = userRepository;
        this.accessRepository = accessRepository;
    }

    /** User by id; {@code BusinessRuleException("Utilizador não encontrado.")} if it does not exist. */
    public AppUser require(Long id) {
        return find(id).orElseThrow(() -> new BusinessRuleException(NOT_FOUND));
    }

    public Optional<AppUser> find(Long id) {
        return id == null ? Optional.empty() : userRepository.findById(id);
    }

    /** User by username; {@code BusinessRuleException("Utilizador não encontrado.")} if it does not exist. */
    public AppUser requireByUsername(String username) {
        return findByUsername(username).orElseThrow(() -> new BusinessRuleException(NOT_FOUND));
    }

    public Optional<AppUser> findByUsername(String username) {
        return username == null ? Optional.empty() : userRepository.findByUsername(username);
    }

    /** All platform users (superadmin view). */
    public List<AppUser> listAll() {
        return userRepository.findAll();
    }

    /** Users with access to the company, ordered by name. */
    public List<AppUser> listForCompany(Long companyId) {
        return userRepository.findDistinctByCompanyAccessesCompanyIdOrderByName(companyId);
    }

    /** Accesses to the company with the given role whose user is active. */
    public long countActiveByCompanyAndRole(Long companyId, String role) {
        return accessRepository.countActiveByCompanyIdAndRole(companyId, role);
    }

    /** Number of accesses (users) granted to the company. */
    public long countAccessesForCompany(Long companyId) {
        return accessRepository.countByCompanyId(companyId);
    }
}
