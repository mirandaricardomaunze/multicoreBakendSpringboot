package mz.multicore.erp.modules.comercial;

import jakarta.persistence.EntityManager;
import mz.multicore.erp.modules.comercial.model.*;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import mz.multicore.erp.modules.company.model.Company;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reports and the customer projects walk the lines of many invoices. With default_batch_fetch_size the lazy lines are
 * loaded in batches: a fixed number of queries, not one per invoice (N+1, audit 2026-12-01).
 */
@DataJpaTest(showSql = false, properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "logging.level.org.hibernate.stat=OFF",
        "logging.level.org.hibernate.SQL=OFF",
        "logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=OFF"
})
class InvoiceLinesBatchFetchHarnessTest {

    @Autowired private EntityManager entityManager;
    @Autowired private InvoiceRepository repository;

    @Test
    void walkingTheLinesOfTwentyInvoices_takesAFixedNumberOfQueries() {
        Company company = new Company();
        company.setName("Lotes");
        company.setTaxId("company-lotes");
        entityManager.persist(company);
        Client client = new Client();
        client.setName("Cliente");
        client.setTaxId("client-lotes");
        client.setEmail("cliente@example.test");
        entityManager.persist(client);
        Product product = new Product();
        product.setSku("LOT-1");
        product.setName("Arroz");
        product.setUnitPrice(BigDecimal.TEN);
        entityManager.persist(product);
        for (int i = 0; i < 20; i++) {
            Invoice invoice = new Invoice();
            invoice.setCompany(company);
            invoice.setClient(client);
            invoice.setStatus(InvoiceStatus.PAID);
            invoice.setTotalAmount(BigDecimal.TEN);
            for (int l = 0; l < 2; l++) {
                InvoiceLine line = new InvoiceLine();
                line.setProduct(product);
                line.setQuantity(BigDecimal.ONE);
                line.setUnitPrice(BigDecimal.TEN);
                line.setTaxRate(BigDecimal.ZERO);
                line.setLineTotal(BigDecimal.TEN);
                invoice.addLine(line);
            }
            entityManager.persist(invoice);
        }
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        int lines = repository.findByCompanyId(company.getId()).stream().mapToInt(invoice -> invoice.getLines().size()).sum();

        assertThat(lines).isEqualTo(40);
        assertThat(statistics.getPrepareStatementCount()).as("sem lotes eram 21 consultas (1 + uma por fatura)").isLessThanOrEqualTo(4);
    }
}
