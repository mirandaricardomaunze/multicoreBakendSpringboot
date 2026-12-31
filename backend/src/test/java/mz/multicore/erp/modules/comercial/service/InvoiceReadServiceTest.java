package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The invoice read used by the approval dossier is scoped to the active company. */
class InvoiceReadServiceTest {

    @AfterEach
    void clear() {
        CurrentUserContext.clear();
    }

    @Test
    void invoiceOfAnotherCompanyIsNotFound() {
        InvoiceRepository repository = mock(InvoiceRepository.class);
        when(repository.findByIdAndCompanyId(5L, 2L)).thenReturn(Optional.empty());
        CurrentUserContext.setCurrentUser("gestor", "MANAGER");
        CurrentUserContext.setCurrentCompanyId(2L);

        InvoiceReadService service = new InvoiceReadService(repository, mock(ComercialInvoiceLifecycleService.class));

        assertThatThrownBy(() -> service.getInvoice(5L))
                .isInstanceOf(BusinessRuleException.class).hasMessage("Documento não encontrado.");
        verify(repository).findByIdAndCompanyId(5L, 2L);
    }
}
