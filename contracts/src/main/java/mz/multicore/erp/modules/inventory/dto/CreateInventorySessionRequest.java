package mz.multicore.erp.modules.inventory.dto;

import jakarta.validation.constraints.Size;

/**
 * Pedido de abertura de sessão de inventário físico.
 * <p>
 * {@code blindCounting} mantém-se só para compatibilidade com desktops antigos e é ignorado pelo servidor:
 * quem vê os valores do sistema decide-se pelo perfil (SPEC-ICF §4.2). Os clientes novos enviam {@code false}.
 */
public record CreateInventorySessionRequest(
        @Size(max = 255, message = "A descrição não pode exceder 255 caracteres.")
        String description,

        boolean blindCounting,

        @Size(max = 100, message = "O filtro de categoria não pode exceder 100 caracteres.")
        String categoryFilter
) {}
