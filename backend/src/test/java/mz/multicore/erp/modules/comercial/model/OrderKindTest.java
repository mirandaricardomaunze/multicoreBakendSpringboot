package mz.multicore.erp.modules.comercial.model;

import mz.multicore.erp.modules.comercial.dto.CreateOrderRequest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ED-01..05 and ED-08 - the channel as a fact of the document.
 *
 * <p>See docs/ENCOMENDA_DUAS_VIAS_SPEC.md. What these assertions protect is the link between the channel
 * and the three decisions that depend on it: approval, document format and the picking circuit.
 */
class OrderKindTest {

    @Test // ED-01 / ED-02
    void aprovacaoEExigidaSoNaEncomendaA4() {
        assertTrue(OrderKind.FORMAL_ORDER.requiresApproval());
        assertFalse(OrderKind.PICKING_REQUEST.requiresApproval());
    }

    @Test // ED-03
    void oTalaoTermicoEDoPedidoDeSeparacao() {
        assertTrue(OrderKind.PICKING_REQUEST.isThermal());
        assertFalse(OrderKind.FORMAL_ORDER.isThermal());
        assertTrue(OrderKind.PICKING_REQUEST.usesSeparationFlow());
        assertFalse(OrderKind.FORMAL_ORDER.usesSeparationFlow());
    }

    @Test // ED-04
    void osRotulosSaoEmPortuguesENaoCodigosInternos() {
        for (OrderKind kind : OrderKind.values()) {
            assertFalse(kind.label().contains("_"), "rótulo com código interno: " + kind.label());
            assertNotEquals(kind.name(), kind.label());
        }
        assertEquals("Encomenda (A4)", OrderKind.FORMAL_ORDER.label());
        assertEquals("Pedido de separação", OrderKind.PICKING_REQUEST.label());
    }

    @Test // ED-05
    void semViaDeclaradaAEncomendaEA4() {
        assertEquals(OrderKind.FORMAL_ORDER, OrderKind.orDefault(null));
        assertEquals(OrderKind.PICKING_REQUEST, OrderKind.orDefault(OrderKind.PICKING_REQUEST));
    }

    @Test // ED-08
    void oConstrutorAntigoDoPedidoContinuaAFuncionar() {
        // Backward compatibility: whoever built the request before the channel existed still compiles
        // and falls into the channel the system always had on the commercial door.
        CreateOrderRequest request = new CreateOrderRequest(1L, null, 2L, 3L, List.of());

        assertEquals(OrderKind.FORMAL_ORDER, request.effectiveKind());
    }

    @Test // ED-05 (fronteira HTTP)
    void pedidoSemViaExplicitaResolveParaA4() {
        CreateOrderRequest request = new CreateOrderRequest(1L, null, 2L, 3L, List.of(), null);

        assertEquals(OrderKind.FORMAL_ORDER, request.effectiveKind());
    }

    @Test // ED-06 (the channel is stored on the document)
    void aEncomendaNasceComViaNaoNula() {
        assertNotNull(new Order().getKind(), "uma encomenda sem via não deve existir");
        assertEquals(OrderKind.FORMAL_ORDER, new Order().getKind());
    }
}
