package mz.multicore.erp.modules.comercial;

import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.repository.ClientRepository;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Regression of the multi-tenant bug in document numbering.
 *
 * <p>The document number is generated <b>per company</b> (each NUIT has its own gapless series). Before the
 * fix, the {@code invoices.invoice_number} column had a <b>global</b> {@code UNIQUE} constraint, so
 * two companies reaching the same number (e.g. both {@code FT-2026/1}) collided with an integrity
 * error - <b>even without concurrency</b>. The fix replaced it with
 * {@code UNIQUE(company_id, invoice_number)} (annotation on the entity + migration {@code V31}).
 *
 * <p>JPA layer test (H2, lightweight): uniqueness is a <b>database</b> rule, so it cannot be
 * exercised with <i>mock</i> repositories - it needs real persistence.
 */
@DataJpaTest
class InvoiceNumberUniquenessPerCompanyTest {

    @Autowired private CompanyRepository companyRepository;
    @Autowired private ClientRepository clientRepository;
    @Autowired private InvoiceRepository invoiceRepository;

    @Test
    void mesmoNumeroPermitidoEmEmpresasDiferentes() {
        Company a = company("Empresa A", "100000001");
        Company b = company("Empresa B", "100000002");
        Client clientA = client("Cliente A", "200000001");
        Client clientB = client("Cliente B", "200000002");

        invoiceRepository.saveAndFlush(invoice("FT-2026/1", a, clientA));

        // Antes do fix a UNIQUE global rebentava aqui; agora as duas empresas coexistem.
        assertDoesNotThrow(() -> invoiceRepository.saveAndFlush(invoice("FT-2026/1", b, clientB)));
        assertEquals(2, invoiceRepository.count());
    }

    @Test
    void mesmoNumeroRejeitadoNaMesmaEmpresa() {
        Company a = company("Empresa A", "100000003");
        Client clientA = client("Cliente A", "200000003");

        invoiceRepository.saveAndFlush(invoice("FT-2026/1", a, clientA));

        // Uniqueness per company remains: repeating the number within the same company is rejected.
        assertThrows(DataIntegrityViolationException.class,
                () -> invoiceRepository.saveAndFlush(invoice("FT-2026/1", a, clientA)));
    }

    private Company company(String name, String taxId) {
        Company c = new Company();
        c.setName(name);
        c.setTaxId(taxId);
        return companyRepository.saveAndFlush(c);
    }

    private Client client(String name, String taxId) {
        Client c = new Client();
        c.setName(name);
        c.setTaxId(taxId);
        c.setEmail(taxId + "@example.co.mz");
        return clientRepository.saveAndFlush(c);
    }

    private Invoice invoice(String number, Company company, Client client) {
        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(number);
        invoice.setCompany(company);
        invoice.setClient(client);
        return invoice;
    }
}
