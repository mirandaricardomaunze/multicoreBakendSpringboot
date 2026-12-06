package mz.multicore.erp.modules.pos.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.pos.repository.TillSessionRepository;
import mz.multicore.erp.modules.users.service.AppUserLookup;
import org.springframework.stereotype.Component;

/**
 * Who may take over a till at a shift handover: an active user of the company with no other open till.
 * Without this, a typo left the till with an operator nobody can log in as, and an operator with two open
 * tills made every "my active session" lookup fail.
 */
@Component
public class PosIncomingOperatorCheck {

    private final AppUserLookup userLookup;
    private final TillSessionRepository tillSessionRepository;

    public PosIncomingOperatorCheck(AppUserLookup userLookup, TillSessionRepository tillSessionRepository) {
        this.userLookup = userLookup;
        this.tillSessionRepository = tillSessionRepository;
    }

    public void require(String incoming, Long companyId) {
        boolean activeUser = userLookup.listForCompany(companyId).stream()
                .anyMatch(u -> u.isActive() && incoming.equalsIgnoreCase(u.getUsername()));
        if (!activeUser) {
            throw new BusinessRuleException("O operador de entrada '" + incoming + "' não é um utilizador activo desta empresa.");
        }
        if (tillSessionRepository.findActiveSessionForOperator(incoming, "OPEN", companyId).isPresent()) {
            throw new BusinessRuleException("O operador de entrada '" + incoming + "' já tem uma sessão de caixa aberta.");
        }
    }
}
