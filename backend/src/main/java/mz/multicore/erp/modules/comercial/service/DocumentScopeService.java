package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.security.OwnDocumentsGuard;
import mz.multicore.erp.modules.comercial.dto.DocumentScopeDTO;
import org.springframework.stereotype.Service;

/** Tells the screens which sales documents the current user sees (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §7.7). */
@Service
public class DocumentScopeService {

    public DocumentScopeDTO current() {
        return new DocumentScopeDTO(!OwnDocumentsGuard.scope().includesEverything());
    }
}
