package mz.multicore.erp.modules.fleet;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.accounting.model.JournalSource;
import mz.multicore.erp.modules.accounting.repository.JournalEntryRepository;
import mz.multicore.erp.modules.accounting.service.ChartOfAccountsService;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.financeira.model.TreasuryAccount;
import mz.multicore.erp.modules.financeira.model.TreasuryAccountType;
import mz.multicore.erp.modules.financeira.repository.TreasuryAccountRepository;
import mz.multicore.erp.modules.financeira.service.TreasuryAccountProvisioningService;
import mz.multicore.erp.modules.fleet.dto.FuelLogDTO;
import mz.multicore.erp.modules.fleet.dto.RecordFuelLogRequest;
import mz.multicore.erp.modules.fleet.dto.RecordMaintenanceRequest;
import mz.multicore.erp.modules.fleet.dto.VehicleMaintenanceDTO;
import mz.multicore.erp.modules.fleet.model.MaintenanceType;
import mz.multicore.erp.modules.fleet.model.Vehicle;
import mz.multicore.erp.modules.fleet.repository.VehicleRepository;
import mz.multicore.erp.modules.fleet.service.FleetMaintenanceService;
import mz.multicore.erp.modules.fleet.service.FleetService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test report 2026-12-26: a refuelling of 862,50 MT was credited to 1101 Caixa geral, which went to -493,38 MT, while
 * Tesouraria kept its 300 MT. Refuelling and maintenance now take the money out of the cash account as well.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:fleet-cash-outflow;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@ActiveProfiles("test")
@Transactional
class FleetCashOutflowTreasuryTest {

    @Autowired private FleetService fleetService;
    @Autowired private FleetMaintenanceService maintenanceService;
    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private ChartOfAccountsService chartOfAccountsService;
    @Autowired private JournalEntryRepository journalEntryRepository;
    @Autowired private TreasuryAccountProvisioningService provisioning;
    @Autowired private TreasuryAccountRepository treasuryAccountRepository;

    private Company company;
    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        company = new Company();
        company.setName("Empresa Frota Tesouraria");
        company.setTaxId("400100300");
        company = companyRepository.save(company);
        CurrentUserContext.setCurrentCompanyId(company.getId());
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        chartOfAccountsService.seedDefaultChart();
        provisioning.ensureCashAccount(company);
        TreasuryAccount cash = cash();
        cash.setBalance(new BigDecimal("300.00"));
        treasuryAccountRepository.save(cash);

        vehicle = new Vehicle();
        vehicle.setCompany(company);
        vehicle.setLicensePlate("ABC-123-MP");
        vehicle.setMake("Toyota");
        vehicle.setModel("Hilux");
        vehicle.setManufacturingYear(2020);
        vehicle.setCurrentOdometerKm(new BigDecimal("1000"));
        vehicle = vehicleRepository.save(vehicle);
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void refuellingTakesTheCostOutOfTheCashAccount() {
        // 11,5 l x 75 MT = 862,50 MT, as in the report.
        FuelLogDTO log = fleetService.recordFuel(company.getId(), new RecordFuelLogRequest(
                vehicle.getId(), null, new BigDecimal("1100"), new BigDecimal("11.5"), new BigDecimal("75"), "Posto", "Motorista"));

        assertEquals(0, new BigDecimal("-562.50").compareTo(cash().getBalance()), "Tesouraria " + cash().getBalance());
        assertTrue(journalEntryRepository.findByCompanyIdAndSourceAndSourceDocumentId(
                company.getId(), JournalSource.FLEET_FUEL, log.id()).isPresent(), "lançamento do abastecimento");
    }

    @Test
    void maintenanceTakesTheCostOutOfTheCashAccount() {
        VehicleMaintenanceDTO m = maintenanceService.record(new RecordMaintenanceRequest(
                vehicle.getId(), MaintenanceType.SERVICE, null, new BigDecimal("1200"), "Oficina", "Revisão", new BigDecimal("120")));

        assertEquals(0, new BigDecimal("180.00").compareTo(cash().getBalance()), "Tesouraria " + cash().getBalance());
        assertTrue(journalEntryRepository.findByCompanyIdAndSourceAndSourceDocumentId(
                company.getId(), JournalSource.FLEET_MAINTENANCE, m.id()).isPresent(), "lançamento da manutenção");
    }

    private TreasuryAccount cash() {
        return treasuryAccountRepository.findByCompanyIdOrderByName(company.getId()).stream()
                .filter(a -> a.getAccountType() == TreasuryAccountType.CASH).findFirst().orElseThrow();
    }
}
