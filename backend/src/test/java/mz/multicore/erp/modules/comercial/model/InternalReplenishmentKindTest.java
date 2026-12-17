package mz.multicore.erp.modules.comercial.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * RI-01..06 - the internal replenishment channel and, above all, the lock it carries.
 *
 * <p>See docs/REPOSICAO_INTERNA_SPEC.md §3. {@code isBillable()} is not a read convenience:
 * it is what prevents stock from leaving twice for the same goods.
 */
class InternalReplenishmentKindTest {

    @Test // RI-01
    void aReposicaoInternaNaoPassaPorAprovacao() {
        // What approves is the transfer, which already requires a manager or administrator to move stock.
        assertFalse(OrderKind.INTERNAL_REPLENISHMENT.requiresApproval());
    }

    @Test // RI-02 / RI-03
    void aReposicaoInternaETrabalhoDeArmazem() {
        assertTrue(OrderKind.INTERNAL_REPLENISHMENT.isThermal());
        assertTrue(OrderKind.INTERNAL_REPLENISHMENT.usesSeparationFlow());
    }

    @Test // RI-04 / RI-05 💰
    void soAsViasDeVendaSaoFacturaveis() {
        assertFalse(OrderKind.INTERNAL_REPLENISHMENT.isBillable(),
                "facturar uma reposição interna faria o stock sair duas vezes");
        assertTrue(OrderKind.FORMAL_ORDER.isBillable());
        assertTrue(OrderKind.PICKING_REQUEST.isBillable());
    }

    @Test // RI-04 (a outra ponta da trava)
    void soAReposicaoInternaViraTransferencia() {
        assertTrue(OrderKind.INTERNAL_REPLENISHMENT.usesWarehouseTransfer());
        assertFalse(OrderKind.FORMAL_ORDER.usesWarehouseTransfer());
        assertFalse(OrderKind.PICKING_REQUEST.usesWarehouseTransfer());
    }

    @Test // RI-07 (it is the channel that requires the destination)
    void soAReposicaoInternaExigeArmazemDeDestino() {
        assertTrue(OrderKind.INTERNAL_REPLENISHMENT.requiresDestinationWarehouse());
        assertFalse(OrderKind.FORMAL_ORDER.requiresDestinationWarehouse());
        assertFalse(OrderKind.PICKING_REQUEST.requiresDestinationWarehouse());
    }

    @Test // RI-06
    void oRotuloEEmPortuguesENaoUmCodigoInterno() {
        assertEquals("Reposição interna", OrderKind.INTERNAL_REPLENISHMENT.label());
        for (OrderKind kind : OrderKind.values()) {
            assertFalse(kind.label().contains("_"), "rótulo com código interno: " + kind.label());
        }
    }

    @Test // the sales channels did not change
    void asViasQueJaExistiamContinuamComoEstavam() {
        assertTrue(OrderKind.FORMAL_ORDER.requiresApproval());
        assertFalse(OrderKind.FORMAL_ORDER.isThermal());
        assertFalse(OrderKind.FORMAL_ORDER.usesSeparationFlow());
        assertFalse(OrderKind.PICKING_REQUEST.requiresApproval());
        assertTrue(OrderKind.PICKING_REQUEST.isThermal());
        assertTrue(OrderKind.PICKING_REQUEST.usesSeparationFlow());
    }
}
