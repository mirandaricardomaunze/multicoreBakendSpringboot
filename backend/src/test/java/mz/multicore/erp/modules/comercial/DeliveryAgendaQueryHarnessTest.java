package mz.multicore.erp.modules.comercial;

import jakarta.persistence.EntityManager;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.DeliveryGuide;
import mz.multicore.erp.modules.comercial.model.DeliveryGuideStatus;
import mz.multicore.erp.modules.comercial.model.DeliveryPeriod;
import mz.multicore.erp.modules.comercial.model.DeliveryStatus;
import mz.multicore.erp.modules.comercial.repository.DeliveryGuideRepository;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** EN-03: the day's schedule reads only approved guides scheduled for that day, in the given company. */
@DataJpaTest(showSql = false, properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "logging.level.org.hibernate.SQL=OFF",
        "logging.level.org.springframework=WARN"
})
class DeliveryAgendaQueryHarnessTest {
    @Autowired private EntityManager entityManager;
    @Autowired private DeliveryGuideRepository repository;

    @Test
    void en03_findScheduledForDay_filtraDiaEmpresaEstadoDaGuiaEDaEntrega() {
        LocalDate day = LocalDate.now().plusDays(1);
        Company company = company("A");
        Company other = company("B");
        Client client = client();
        Warehouse warehouse = warehouse(company);
        Warehouse otherWarehouse = warehouse(other);

        guide(company, client, warehouse, "GR-1", DeliveryGuideStatus.APPROVED, DeliveryStatus.SCHEDULED, day);
        guide(company, client, warehouse, "GR-2", DeliveryGuideStatus.APPROVED, DeliveryStatus.NOT_DELIVERED, day);
        guide(company, client, warehouse, "GR-3", DeliveryGuideStatus.APPROVED, DeliveryStatus.DELIVERED, day);
        guide(company, client, warehouse, "GR-4", DeliveryGuideStatus.APPROVED, DeliveryStatus.SCHEDULED, day.plusDays(1));
        guide(company, client, warehouse, "GR-5", DeliveryGuideStatus.CANCELLED, DeliveryStatus.SCHEDULED, day);
        guide(company, client, warehouse, "GR-6", DeliveryGuideStatus.APPROVED, DeliveryStatus.UNSCHEDULED, day);
        guide(other, client, otherWarehouse, "GR-7", DeliveryGuideStatus.APPROVED, DeliveryStatus.SCHEDULED, day);
        entityManager.flush();
        entityManager.clear();

        List<DeliveryGuide> found = repository.findScheduledForDay(company.getId(), day);

        assertThat(found).extracting(DeliveryGuide::getGuideNumber).containsExactlyInAnyOrder("GR-1", "GR-2", "GR-3");
        assertThat(found.get(0).getClient().getName()).isEqualTo("Obra Sol");
    }

    private Company company(String name) {
        Company company = new Company();
        company.setName(name);
        company.setTaxId("company-" + name);
        entityManager.persist(company);
        return company;
    }

    private Client client() {
        Client client = new Client();
        client.setName("Obra Sol");
        client.setTaxId("client-obra-sol");
        entityManager.persist(client);
        return client;
    }

    private Warehouse warehouse(Company company) {
        Warehouse warehouse = new Warehouse();
        warehouse.setName("Armazém " + company.getName());
        warehouse.setCompany(company);
        entityManager.persist(warehouse);
        return warehouse;
    }

    private void guide(Company company, Client client, Warehouse warehouse, String number,
                       DeliveryGuideStatus status, DeliveryStatus deliveryStatus, LocalDate day) {
        DeliveryGuide guide = new DeliveryGuide();
        guide.setCompany(company);
        guide.setClient(client);
        guide.setWarehouse(warehouse);
        guide.setGuideNumber(number);
        guide.setGuideDate(LocalDateTime.now());
        guide.setStatus(status);
        guide.setDeliveryStatus(deliveryStatus);
        guide.setScheduledDate(day);
        guide.setScheduledPeriod(DeliveryPeriod.MORNING);
        guide.setDeliveryVehicleId(30L);
        guide.setDeliveryVehicleLabel("AAA-123-MC");
        entityManager.persist(guide);
    }
}
