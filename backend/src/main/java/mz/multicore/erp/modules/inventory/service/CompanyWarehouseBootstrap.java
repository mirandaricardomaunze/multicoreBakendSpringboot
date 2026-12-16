package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.events.CompanyCreatedEvent;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.model.WarehouseType;
import mz.multicore.erp.modules.inventory.repository.WarehouseRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gives a new company its first warehouse, "Loja", open for sales. Invoices and the POS need a
 * warehouse; without it a new company could not issue its first invoice. Runs inside the
 * registration transaction.
 */
@Component
public class CompanyWarehouseBootstrap {

    static final String NAME = "Loja";
    static final String NUMBER = "ARM-01";

    private final CompanyLookup companyLookup;
    private final WarehouseRepository warehouseRepository;
    private final WarehouseCommandService warehouseCommands;

    public CompanyWarehouseBootstrap(CompanyLookup companyLookup, WarehouseRepository warehouseRepository,
                                     WarehouseCommandService warehouseCommands) {
        this.companyLookup = companyLookup;
        this.warehouseRepository = warehouseRepository;
        this.warehouseCommands = warehouseCommands;
    }

    @EventListener
    @Transactional
    public void onCompanyCreated(CompanyCreatedEvent event) {
        if (!warehouseRepository.findByCompanyId(event.companyId()).isEmpty()) return;
        Company company = companyLookup.require(event.companyId());
        Warehouse warehouse = new Warehouse();
        warehouse.setName(NAME);
        warehouse.setWarehouseNumber(NUMBER);
        warehouse.setLocation(company.formattedAddress());
        warehouse.setType(WarehouseType.STORE);
        warehouse.setAllowsSales(true);
        warehouse.setActive(true);
        warehouse.setCompany(company);
        warehouseCommands.saveWarehouse(warehouse);
    }
}
