package mz.multicore.erp.modules.activity.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;

/** Whether a company shows one menu module; no rows at all means the company never chose. */
@Entity
@Table(name = "company_menu_modules", uniqueConstraints = {
        @UniqueConstraint(name = "uk_company_menu_module", columnNames = {"company_id", "module"})
})
@Getter
@Setter
public class CompanyMenuModule extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Enumerated(EnumType.STRING)
    @Column(name = "module", nullable = false, length = 40)
    private MenuModule module;

    @Column(name = "visible", nullable = false)
    private boolean visible;
}
