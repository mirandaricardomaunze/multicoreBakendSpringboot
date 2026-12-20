package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.client.ComercialApiClient;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.ModernMessageDialog;
import mz.multicore.erp.gui.components.PrintPreviewDialog;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.comercial.dto.CreateOrderRequest;
import mz.multicore.erp.modules.comercial.dto.OrderDTO;
import mz.multicore.erp.modules.comercial.dto.UpdateOrderRequest;
import mz.multicore.erp.modules.comercial.model.OrderKind;
import mz.multicore.erp.modules.inventory.dto.WarehouseDTO;

import javax.swing.SwingUtilities;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Issuing an order from the editor: validates the draft and sends it through the door of its flow.
 *
 * <p>The two flows leave from here by different paths — the picking request reserves stock and goes
 * to the warehouse; the A4 order goes to the approvals engine. See
 * {@code docs/ENCOMENDA_DUAS_VIAS_SPEC.md}.
 */
final class CommercialOrderSubmission {
    private CommercialOrderSubmission() {}

    /** Guardar a partir do editor: valida+cria, informa, recarrega a lista e volta. Erro mantém o editor. */
    static void save(ComercialPanel owner, ComercialApiClient api) {
        CommercialOrderEditorActions.stopCellEditing(owner);
        try {
            if (owner.editingOrder != null) {
                UpdateOrderRequest request = buildUpdateRequest(owner);
                UIHelper.runWithProgress(owner, "A guardar alterações da encomenda…",
                        () -> api.updateOrder(owner.editingOrder.id(), request),
                        updated -> announceUpdate(owner, updated),
                        error -> owner.showCommercialError("actualizar encomenda", error));
                return;
            }
            CreateOrderRequest request = buildRequest(owner);
            if (request.effectiveKind().requiresApproval()) {
                UIHelper.runWithProgress(owner, "A registar encomenda e submeter a aprovação…",
                        () -> api.createOrder(request),
                        created -> announce(owner, created,
                                "Submetida a aprovação (" + DisplayNumbers.money(created.totalAmount()) + " MT)."),
                        error -> owner.showCommercialError("criar encomenda", error));
                return;
            }
            if (request.effectiveKind() == OrderKind.INTERNAL_REPLENISHMENT) {
                UIHelper.runWithProgress(owner, "A registar reposição interna…",
                        () -> api.createOrder(request),
                        created -> announce(owner, created,
                                "Pronta para conversão em transferência entre armazéns."),
                        error -> owner.showCommercialError("criar reposição interna", error));
                return;
            }
            String idempotencyKey = UUID.randomUUID().toString();
            UIHelper.runWithProgress(owner, "A enviar pedido e reservar stock…",
                    () -> api.submitFulfillmentOrder(request, idempotencyKey,
                            CustomerOrderFulfillmentActions.terminalName()),
                    created -> announce(owner, created,
                            "Enviado para separação e stock reservado (" + DisplayNumbers.money(created.totalAmount()) + " MT)."),
                    error -> owner.showCommercialError("criar encomenda", error));
        } catch (Exception ex) {
            owner.showCommercialError("criar encomenda", ex);
        }
    }

    private static void announce(ComercialPanel owner, OrderDTO created, String estado) {
        OrderEditorExtras.afterSave(owner, created);
        owner.lastCreatedOrder = created;
        owner.clearOrderEditorDirty();
        owner.showCommercialSuccess("Encomenda " + created.orderNumber() + " criada. " + estado);
        owner.loadOrdersTable();
        owner.backToOrdersList();
    }

    private static void announceUpdate(ComercialPanel owner, OrderDTO updated) {
        boolean wasWithWarehouse = owner.editingOrder != null
                && CommercialOrderLifecycleCoordinator.isAmendableInSeparation(owner.editingOrder.status());
        boolean warehouseHasWork = wasWithWarehouse && "IN_SEPARATION".equalsIgnoreCase(updated.status())
                && !quantitiesByProduct(owner.editingOrder).equals(quantitiesByProduct(updated));
        OrderEditorExtras.afterSave(owner, updated);
        owner.lastCreatedOrder = updated;
        owner.editingOrder = updated;
        owner.clearOrderEditorDirty();
        owner.showCommercialSuccess("Encomenda " + updated.orderNumber() + " actualizada.");
        owner.loadOrdersTable();
        owner.backToOrdersList();
        if (warehouseHasWork) offerAdjustmentSheet(owner, updated);
    }

    private static Map<Long, BigDecimal> quantitiesByProduct(OrderDTO order) {
        Map<Long, BigDecimal> totals = new HashMap<>();
        if (order.lines() != null) {
            order.lines().forEach(line -> totals.merge(line.productId(), line.quantity(), BigDecimal::add));
        }
        totals.replaceAll((id, qty) -> qty.stripTrailingZeros());
        return totals;
    }

    /** The order was already with the warehouse: the adjustment sheet says what extra to pick and what to return. */
    private static void offerAdjustmentSheet(ComercialPanel owner, OrderDTO updated) {
        if (!ModernMessageDialog.confirm(SwingUtilities.getWindowAncestor(owner), FeedbackType.INFO,
                "Folha de ajuste de separação",
                "A encomenda " + updated.orderNumber() + " voltou a \"Em separação\". Imprimir agora a folha de ajuste "
                        + "com os artigos a separar e a devolver à prateleira?",
                "Imprimir folha")) return;
        UIHelper.runWithProgress(owner, "A gerar folha de ajuste de separação…",
                () -> owner.comercialApiClient.printSeparationAdjustment(updated.id()),
                pdf -> PrintPreviewDialog.show(owner, pdf, "ajuste-separacao-" + updated.id()),
                error -> owner.showCommercialError("imprimir folha de ajuste de separação", error));
    }

    private static UpdateOrderRequest buildUpdateRequest(ComercialPanel owner) {
        if (owner.editingOrder == null) {
            throw new RuntimeException("Seleccione a encomenda que pretende actualizar.");
        }
        if (owner.draftOrderLines.isEmpty()) {
            throw new RuntimeException("Adicione pelo menos um item à encomenda.");
        }
        validateLines(owner);
        int warehouseIndex = owner.orderWarehouseCombo.getSelectedIndex();
        if (warehouseIndex < 0 || warehouseIndex >= owner.warehousesList.size()) {
            throw new RuntimeException("Seleccione o armazém.");
        }
        Long clientId = null;
        String walkInName = null;
        String typedUpdate = owner.orderClientWalkInField == null ? "" : owner.orderClientWalkInField.getText().trim();
        if (!typedUpdate.isEmpty()) walkInName = typedUpdate;
        int clientIndex = owner.orderClientCombo.getSelectedIndex();
        if (clientIndex > 0 && clientIndex - 1 < owner.clientsList.size()) {
            var selected = owner.clientsList.get(clientIndex - 1);
            if ("000000000".equals(selected.taxId()) || "Consumidor Final".equalsIgnoreCase(selected.name())) {
                clientId = null;
            } else {
                clientId = selected.id();
            }
        }
        WarehouseDTO warehouse = owner.warehousesList.get(warehouseIndex);
        Long destinationId = owner.editingOrder.kind().requiresDestinationWarehouse()
                ? destinationWarehouseId(owner, warehouse) : null;
        String updateNotes = owner.orderNotesField == null ? null : owner.orderNotesField.getText().trim();
        if (updateNotes != null && updateNotes.isEmpty()) updateNotes = null;
        String paymentTerms = owner.orderPaymentTermsCombo != null && owner.orderPaymentTermsCombo.getSelectedItem() != null
                ? owner.orderPaymentTermsCombo.getSelectedItem().toString().trim() : null;
        return new UpdateOrderRequest(owner.editingOrder.version(), clientId, walkInName,
                warehouse.id(), destinationId, new ArrayList<>(owner.draftOrderLines), updateNotes, paymentTerms);
    }

    /** Draft validation. Throws {@link RuntimeException} on error to keep the editor open. */
    private static CreateOrderRequest buildRequest(ComercialPanel owner) {
        if (owner.warehousesList.isEmpty()) {
            throw new RuntimeException("Nenhum armazém disponível para a empresa actual.");
        }
        if (owner.draftOrderLines.isEmpty()) {
            throw new RuntimeException("Adicione pelo menos um item à encomenda.");
        }
        validateLines(owner);
        int clientIdx = owner.orderClientCombo.getSelectedIndex();
        int whIdx = owner.orderWarehouseCombo.getSelectedIndex();
        if (whIdx < 0) {
            throw new RuntimeException("Seleccione o armazém.");
        }

        // Combo index 0 is "Consumidor Final"; indices >0 map to clientsList[idx-1].
        Long clientId = null;
        String walkInName = null;
        String typedCreate = owner.orderClientWalkInField == null ? "" : owner.orderClientWalkInField.getText().trim();
        if (!typedCreate.isEmpty()) walkInName = typedCreate;
        if (clientIdx > 0 && (clientIdx - 1) < owner.clientsList.size()) {
            var selected = owner.clientsList.get(clientIdx - 1);
            if ("000000000".equals(selected.taxId()) || "Consumidor Final".equalsIgnoreCase(selected.name())) {
                clientId = null;
            } else {
                clientId = selected.id();
            }
        }

        WarehouseDTO warehouse = owner.warehousesList.get(whIdx);
        OrderKind kind = selectedKind(owner);
        String createNotes = owner.orderNotesField == null ? null : owner.orderNotesField.getText().trim();
        if (createNotes != null && createNotes.isEmpty()) createNotes = null;
        if (kind.requiresDestinationWarehouse()) {
            return CreateOrderRequest.replenishment(CurrentUserContext.getCurrentCompanyId(),
                    warehouse.id(), destinationWarehouseId(owner, warehouse),
                    new ArrayList<>(owner.draftOrderLines));
        }
        String paymentTerms = owner.orderPaymentTermsCombo != null && owner.orderPaymentTermsCombo.getSelectedItem() != null
                ? owner.orderPaymentTermsCombo.getSelectedItem().toString().trim() : "Pronto Pagamento";
        return new CreateOrderRequest(clientId, walkInName, CurrentUserContext.getCurrentCompanyId(),
                warehouse.id(), new ArrayList<>(owner.draftOrderLines), kind,
                paymentTerms, OrderEditorExtras.deliveryTerms(owner), OrderEditorExtras.deliveryDays(owner), null, createNotes);
    }

    /** The receiving store. Validated here only so the operator does not have to go to the server to discover the obvious. */
    private static Long destinationWarehouseId(ComercialPanel owner, WarehouseDTO origin) {
        int index = owner.orderDestinationCombo == null ? -1 : owner.orderDestinationCombo.getSelectedIndex();
        if (index < 0 || index >= owner.warehousesList.size()) {
            throw new RuntimeException("Seleccione o armazém de destino: uma reposição interna tem de "
                    + "dizer para que loja vai a mercadoria.");
        }
        WarehouseDTO destination = owner.warehousesList.get(index);
        if (destination.id().equals(origin.id())) {
            throw new RuntimeException("O armazém de destino tem de ser diferente do de origem.");
        }
        return destination.id();
    }

    private static void syncLinesBeforeSave(ComercialPanel owner) {
        for (int row = 0; row < owner.draftOrderLines.size(); row++) {
            var line = owner.draftOrderLines.get(row);
            if (line.productId() == null || line.productId() == 0L) {
                CommercialOrderEditorActions.syncLineFromGrid(owner, row, 0);
            }
        }
    }

    private static void validateLines(ComercialPanel owner) {
        syncLinesBeforeSave(owner);
        for (int row = 0; row < owner.draftOrderLines.size(); row++) {
            var line = owner.draftOrderLines.get(row);
            boolean productExists = owner.productsList.stream()
                    .anyMatch(product -> product.id().equals(line.productId()));
            if (!productExists) throw new RuntimeException("Seleccione o produto da linha " + (row + 1) + ".");
            if (line.quantity() == null || line.quantity().signum() <= 0) {
                throw new RuntimeException("A quantidade da linha " + (row + 1) + " deve ser positiva.");
            }
            var discount = line.discountPercentage() == null ? java.math.BigDecimal.ZERO
                    : line.discountPercentage();
            if (discount.signum() < 0 || discount.compareTo(java.math.BigDecimal.valueOf(100)) > 0) {
                throw new RuntimeException("O desconto da linha " + (row + 1) + " deve ficar entre 0 e 100.");
            }
        }
    }

    /** Flow chosen in the editor. With no choice made, the picking request — the everyday counter use. */
    static OrderKind selectedKind(ComercialPanel owner) {
        Object selected = owner.orderKindCombo == null ? null : owner.orderKindCombo.getSelectedItem();
        return selected instanceof OrderKind kind ? kind : OrderKind.PICKING_REQUEST;
    }
}
