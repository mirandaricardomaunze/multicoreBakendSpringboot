package mz.multicore.erp.modules.hr.dto;

import java.util.List;

/**
 * The two contract alerts, in a single response. See docs/RH_COMPLETO_SPEC.md §B1.
 *
 * <p>They come together on purpose: the bell reloads frequently and already makes four calls per
 * refresh. Two separate endpoints for two lists that are always requested at the same time
 * would be one extra round trip to the server, every time.
 */
public record ContractAlertsDTO(
        /** Contratos vigentes a terminar dentro da janela de aviso (30 dias). */
        List<EmploymentContractDTO> endingSoon,
        /** Contratos cujo período experimental termina dentro da janela curta (7 dias). */
        List<EmploymentContractDTO> probationEndingSoon
) {}
