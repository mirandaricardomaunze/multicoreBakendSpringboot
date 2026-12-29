package mz.multicore.erp.modules.authorization.repository;

import mz.multicore.erp.modules.authorization.model.CompanyRole;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyRoleRepository extends JpaRepository<CompanyRole, Long> {

    @EntityGraph(attributePaths = "permissionKeys")
    List<CompanyRole> findByCompanyIdOrderByName(Long companyId);

    Optional<CompanyRole> findByIdAndCompanyId(Long id, Long companyId);

    Optional<CompanyRole> findFirstByCompanyIdAndNameIgnoreCase(Long companyId, String name);
}
