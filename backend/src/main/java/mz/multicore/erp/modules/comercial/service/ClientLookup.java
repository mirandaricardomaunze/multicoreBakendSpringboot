package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.repository.ClientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Customer read port for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 * It is the only point through which a foreign module reads {@link Client}; writes go through
 * {@link ClientCommandService}. The returned entities serve only for JPA relations inside the backend
 * and never leave to a Controller.
 */
@Service
@Transactional(readOnly = true)
public class ClientLookup {

    static final String NOT_FOUND = "Cliente não encontrado.";

    private final ClientRepository clientRepository;

    public ClientLookup(ClientRepository clientRepository) {
        this.clientRepository = clientRepository;
    }

    /** Company customer; {@code BusinessRuleException("Cliente não encontrado.")} if it does not exist in it. */
    public Client requireForCompany(Long id, Long companyId) {
        return findForCompany(id, companyId).orElseThrow(() -> new BusinessRuleException(NOT_FOUND));
    }

    public Optional<Client> findForCompany(Long id, Long companyId) {
        return id == null ? Optional.empty() : clientRepository.findByIdAndCompaniesId(id, companyId);
    }

    /** Customer by id, without company filter (inherited recurring contracts). */
    public Client require(Long id) {
        return find(id).orElseThrow(() -> new BusinessRuleException(NOT_FOUND));
    }

    public Optional<Client> find(Long id) {
        return id == null ? Optional.empty() : clientRepository.findById(id);
    }

    /** There is a customer with this NUIT linked to the company (same key as manual registration). */
    public boolean existsForCompanyByTaxId(String taxId, Long companyId) {
        return taxId != null && clientRepository.findByTaxIdAndCompaniesId(taxId, companyId).isPresent();
    }

    /** Customer linked to the company with this NUIT (the reference for imported debts, IMPORTACAO_DADOS_SPEC §5.2). */
    public Optional<Client> findForCompanyByTaxId(String taxId, Long companyId) {
        return taxId == null ? Optional.empty() : clientRepository.findByTaxIdAndCompaniesId(taxId, companyId);
    }

    /** There is a customer with this NUIT in any company (shared customer). */
    public boolean existsByTaxId(String taxId) {
        return taxId != null && clientRepository.findByTaxId(taxId).isPresent();
    }

    /** Company customers ordered by name. */
    public List<Client> listForCompany(Long companyId) {
        return clientRepository.findDistinctByCompaniesIdOrderByName(companyId);
    }
}
