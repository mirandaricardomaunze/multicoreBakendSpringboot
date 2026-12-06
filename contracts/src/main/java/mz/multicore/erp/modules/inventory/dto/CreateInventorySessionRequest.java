package mz.multicore.erp.modules.inventory.dto;

import jakarta.validation.constraints.Size;

/**
 * Pedido de abertura de sessão de inventário físico.
 * <p>
 * {@code blindCounting} mantém-se só para compatibilidade com desktops antigos e é ignorado pelo servidor:
 * quem vê os valores do sistema decide-se pelo perfil (SPEC-ICF §4.2). Os clientes novos enviam {@code false}.
 * {@code warehouseId} é obrigatório: cada inventário é de um armazém activo da empresa (SPEC-ICF §5.2).
 */
public record CreateInventorySessionRequest(
        @Size(max = 255, message = "A descrição não pode exceder 255 caracteres.")
        String description,

        boolean blindCounting,

        @Size(max = 100, message = "O filtro de categoria não pode exceder 100 caracteres.")
        String categoryFilter,

        Long warehouseId
) {
    /** Pedidos sem armazém (desktops antigos): o servidor recusa-os com mensagem em PT-MZ. */
    public CreateInventorySessionRequest(String description, boolean blindCounting, String categoryFilter) {
        this(description, blindCounting, categoryFilter, null);
    }
}
