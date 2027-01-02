package mz.multicore.erp.modules.activity.repository;

import mz.multicore.erp.modules.activity.model.CompanyMenuModule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CompanyMenuModuleRepository extends JpaRepository<CompanyMenuModule, Long> {

    List<CompanyMenuModule> findByCompanyIdOrderById(Long companyId);
}
