package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.repository.ClientRepository;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Returns (and creates on demand) the generic customer "Consumidor Final" used in
 * counter sales / orders with no identified customer. Unique by taxId.
 *
 * <p>Normally it already exists: {@link WalkInClientBootstrap} creates it at startup and when a
 * company is created. If it is missing anyway, it is created in a separate transaction. The load test of 2026-11-07 showed
 * why: on a new database, five terminals selling at the same time each tried to create it, the unique
 * key refused four, and four sales failed. Now whoever loses the race reads what the other saved.
 */
@Component
public class WalkInClientProvider {

    public static final String WALK_IN_TAX_ID = "000000000";
    public static final String WALK_IN_NAME = "Consumidor Final";

    private final ClientRepository clientRepository;
    private final CompanyLookup companyLookup;
    private final TransactionTemplate ownTransaction;

    public WalkInClientProvider(ClientRepository clientRepository, CompanyLookup companyLookup,
                                PlatformTransactionManager transactionManager) {
        this.clientRepository = clientRepository;
        this.companyLookup = companyLookup;
        this.ownTransaction = new TransactionTemplate(transactionManager);
        this.ownTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional
    public Client getOrCreate() {
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        return clientRepository.findByTaxIdAndCompaniesId(WALK_IN_TAX_ID, companyId)
                .orElseGet(() -> {
                    ensureFor(companyId);
                    return clientRepository.findByTaxIdAndCompaniesId(WALK_IN_TAX_ID, companyId)
                            .orElseThrow(() -> new IllegalStateException("O cliente Consumidor Final não ficou disponível."));
                });
    }

    /**
     * Ensures the "Consumidor Final" linked to the company, in its own transaction. A unique-key
     * refusal means another terminal created it at the same instant, and that is success, not an error: the
     * sale that asked for the customer stays intact because the failure remained in the separate transaction.
     */
    public void ensureFor(Long companyId) {
        try {
            ownTransaction.executeWithoutResult(status -> linkOrCreate(companyId));
        } catch (DataIntegrityViolationException createdByAnotherTerminal) {
            // Outro posto ganhou a corrida; o registo dele serve.
        }
    }

    private void linkOrCreate(Long companyId) {
        if (clientRepository.findByTaxIdAndCompaniesId(WALK_IN_TAX_ID, companyId).isPresent()) return;
        Client client = clientRepository.findByTaxId(WALK_IN_TAX_ID).orElseGet(() -> {
            Client c = new Client();
            c.setName(WALK_IN_NAME);
            c.setTaxId(WALK_IN_TAX_ID);
            c.setEmail("walkin@local");
            c.setAddress("—");
            c.setCreatedBy("SYSTEM");
            return c;
        });
        client.getCompanies().add(companyLookup.reference(companyId));
        clientRepository.saveAndFlush(client);
    }
}
