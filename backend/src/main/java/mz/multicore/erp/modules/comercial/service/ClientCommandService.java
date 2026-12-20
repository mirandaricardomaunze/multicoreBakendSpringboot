package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.repository.ClientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Customer write commands for the other modules (seeders): they save through here, never through
 * {@link ClientRepository} (docs/MODULE_DECOUPLING_SPEC.md §2). Reading: {@link ClientLookup}.
 */
@Service
@Transactional
public class ClientCommandService {

    private final ClientRepository clientRepository;

    public ClientCommandService(ClientRepository clientRepository) {
        this.clientRepository = clientRepository;
    }

    public Client saveClient(Client client) {
        return clientRepository.save(client);
    }
}
