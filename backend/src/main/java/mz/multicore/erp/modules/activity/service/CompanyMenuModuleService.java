package mz.multicore.erp.modules.activity.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.activity.dto.MenuModuleOptionDTO;
import mz.multicore.erp.modules.activity.model.CompanyMenuModule;
import mz.multicore.erp.modules.activity.model.MenuModule;
import mz.multicore.erp.modules.activity.repository.CompanyMenuModuleRepository;
import mz.multicore.erp.modules.company.model.Company;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/** Menu modules a company shows or hides. Hiding only simplifies the menu: it is not an access rule. */
@Service
public class CompanyMenuModuleService {

    private final CompanyMenuModuleRepository repository;
    private final List<MenuModuleUsage> usages;

    public CompanyMenuModuleService(CompanyMenuModuleRepository repository, List<MenuModuleUsage> usages) {
        this.repository = repository;
        this.usages = usages;
    }

    List<MenuModuleOptionDTO> catalog() {
        return Arrays.stream(MenuModule.values())
                .map(m -> new MenuModuleOptionDTO(m.code(), m.label(), m.description(), m.optional(),
                        m.suggestedProfiles().stream().map(Enum::name).toList()))
                .toList();
    }

    /** Codes of the optional modules that already hold records of the company. */
    @Transactional(readOnly = true)
    public List<String> modulesInUse(Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        return usages.stream().filter(usage -> usage.inUse(companyId)).map(usage -> usage.module().code()).sorted().toList();
    }

    /** Hidden module codes, or null when the company never chose. */
    @Transactional(readOnly = true)
    public List<String> hiddenModules(Long companyId) {
        List<CompanyMenuModule> stored = repository.findByCompanyIdOrderById(companyId);
        if (stored.isEmpty()) return null;
        return stored.stream().filter(row -> !row.isVisible()).map(row -> row.getModule().code()).toList();
    }

    /** Stores the full choice and returns the audit text of what changed, or an empty string. */
    @Transactional
    public String replace(Company company, List<String> hiddenCodes) {
        Set<MenuModule> hidden = parse(hiddenCodes);
        Map<MenuModule, CompanyMenuModule> stored = new EnumMap<>(MenuModule.class);
        repository.findByCompanyIdOrderById(company.getId()).forEach(row -> stored.put(row.getModule(), row));
        List<MenuModule> turnedOff = new ArrayList<>();
        List<MenuModule> turnedOn = new ArrayList<>();
        for (MenuModule module : MenuModule.values()) {
            CompanyMenuModule row = stored.get(module);
            boolean visible = !hidden.contains(module);
            if (visible != (row == null || row.isVisible())) (visible ? turnedOn : turnedOff).add(module);
            if (row == null) {
                row = new CompanyMenuModule();
                row.setCompany(company);
                row.setModule(module);
            }
            row.setVisible(visible);
            repository.save(row);
        }
        return (turnedOff.isEmpty() ? "" : " · módulos escondidos: " + labels(turnedOff))
                + (turnedOn.isEmpty() ? "" : " · módulos mostrados: " + labels(turnedOn));
    }

    static Set<MenuModule> parse(List<String> codes) {
        Set<MenuModule> parsed = EnumSet.noneOf(MenuModule.class);
        for (String code : codes) {
            parsed.add(MenuModule.byCode(code == null ? "" : code.trim())
                    .orElseThrow(() -> new BusinessRuleException("Este módulo não existe ou não pode ser escondido: " + code)));
        }
        return parsed;
    }

    private static String labels(List<MenuModule> modules) {
        return modules.stream().map(MenuModule::label).collect(Collectors.joining(", "));
    }
}
