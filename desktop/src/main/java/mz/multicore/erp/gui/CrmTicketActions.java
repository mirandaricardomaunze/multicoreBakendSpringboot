package mz.multicore.erp.gui;

import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.components.NotesArea;
import mz.multicore.erp.gui.components.FieldValidationException;
import mz.multicore.erp.gui.components.ModernMessageDialog;
import mz.multicore.erp.desktop.client.CRMApiClient;
import mz.multicore.erp.desktop.client.ComercialApiClient;
import mz.multicore.erp.gui.components.ModernButton;
import mz.multicore.erp.gui.components.ModernFormDialog;
import mz.multicore.erp.gui.components.TableFilter;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.modules.comercial.dto.ClientDTO;
import mz.multicore.erp.modules.crm.dto.ChangeTicketStatusRequest;
import mz.multicore.erp.modules.crm.dto.CreateTicketRequest;
import mz.multicore.erp.modules.crm.dto.SupportTicketDTO;
import mz.multicore.erp.modules.crm.dto.UpdateTicketRequest;

import javax.swing.*;
import java.util.List;

/**
 * Actions on support requests: open, assign, take, resolve, void and reopen.
 *
 * <p>Lives outside {@link CRMPanel} for the same reason as {@code StockTransferActions} — the panel
 * handles layout, the use cases are handled here.
 */
final class CrmTicketActions {

    /** PT-MZ labels ↔ names of the backend's {@code TicketPriority} enum. */
    private static final String[] PRIORITY_LABELS = {"Baixa", "Normal", "Alta", "Urgente"};
    private static final String[] PRIORITY_NAMES = {"LOW", "NORMAL", "HIGH", "URGENT"};

    private final CRMPanel owner;
    private final CRMApiClient crmApiClient;
    private final ComercialApiClient comercialApiClient;

    CrmTicketActions(CRMPanel owner, CRMApiClient crmApiClient, ComercialApiClient comercialApiClient) {
        this.owner = owner;
        this.crmApiClient = crmApiClient;
        this.comercialApiClient = comercialApiClient;
    }

    /**
     * Opens a support request. The endpoint has always existed; what was missing was this — there
     * was no way to record a request from the application, only those that came from seed data.
     */
    void createTicket() {
        UIHelper.runWithProgress(owner, "A carregar clientes…",
                comercialApiClient::getClients,
                this::showNewTicketDialog,
                error -> owner.showNotice(FeedbackType.ERROR, "Não foi possível carregar os clientes", error.getMessage()));
    }

    private void showNewTicketDialog(List<ClientDTO> clients) {
        if (clients == null || clients.isEmpty()) {
            owner.showNotice(FeedbackType.WARNING, "Sem clientes registados",
                    "Registe o cliente antes de abrir o pedido.");
            return;
        }

        JComboBox<String> clientCombo = new JComboBox<>();
        UIHelper.styleComboBox(clientCombo);
        for (ClientDTO c : clients) {
            clientCombo.addItem(c.name() + (c.taxId() == null || c.taxId().isBlank() ? "" : " — " + c.taxId()));
        }

        JComboBox<String> priorityCombo = new JComboBox<>(PRIORITY_LABELS);
        UIHelper.styleComboBox(priorityCombo);
        priorityCombo.setSelectedItem("Normal");

        JTextField subjectField = new JTextField();
        JTextField technicianField = new JTextField();
        JTextArea descArea = new JTextArea();
        JScrollPane descScroll = NotesArea.wrap(descArea, 5);

        JPanel form = UIHelper.createDialogForm(
                "Cliente:", clientCombo,
                "Prioridade:", priorityCombo,
                "Assunto:", subjectField,
                "Técnico responsável (opcional):", technicianField,
                "Descrição da avaria / pedido:", descScroll);

        ModernFormDialog dlg = new ModernFormDialog(UIHelper.mainWindow, "Novo Pedido de Assistência",
                "fas-headset", "Registo de um pedido do cliente", form)
                .setConfirmButton("Abrir Pedido", "fas-save");
        dlg.setOnSaveAsync(() -> {
            ClientDTO client = clients.get(Math.max(0, clientCombo.getSelectedIndex()));
            String subject = subjectField.getText().trim();
            if (subject.isEmpty()) throw FieldValidationException.of(subjectField, "O assunto é obrigatório.");
            String description = descArea.getText().trim();
            if (description.isEmpty()) throw FieldValidationException.of(descArea, "A descrição é obrigatória.");

            CreateTicketRequest request = new CreateTicketRequest(
                    client.id(), subject, description,
                    priorityName(priorityCombo), technicianField.getText().trim());
            return () -> crmApiClient.createTicket(request);
        });

        if (dlg.showDialog()) {
            owner.showSuccess("Pedido de assistência «" + subjectField.getText().trim() + "» aberto para "
                    + clients.get(Math.max(0, clientCombo.getSelectedIndex())).name() + ".");
            owner.refreshData();
        }
    }

    void openSelectedTicket() {
        int row = TableFilter.selectedModelRow(owner.ticketsTable);
        if (row < 0) {
            owner.showNotice(FeedbackType.WARNING, "Seleccione um pedido",
                    "Escolha um pedido na tabela para continuar.");
            return;
        }
        showTicketDialog(owner.ticketsList.get(row));
    }

    /**
     * Request details: what can be changed (priority, technician) stays editable; the lifecycle
     * stays in the footer buttons, because each transition has its own rules on the server.
     */
    private void showTicketDialog(SupportTicketDTO ticket) {
        JComboBox<String> priorityCombo = new JComboBox<>(PRIORITY_LABELS);
        UIHelper.styleComboBox(priorityCombo);
        priorityCombo.setSelectedItem(ticket.priorityLabel());

        JTextField technicianField = new JTextField(
                ticket.assignedTechnician() == null ? "" : ticket.assignedTechnician());

        JTextArea descArea = new JTextArea(ticket.description());
        JScrollPane descScroll = NotesArea.wrap(descArea, 5);
        UIHelper.setReadOnly(descArea, true);

        JPanel form = UIHelper.createDialogForm(
                "Cliente:", readOnly(ticket.clientName()),
                "Aberto em:", readOnly(ticket.createdAt().format(CRMPanel.DATE_FMT)),
                "Assunto:", readOnly(ticket.subject()),
                "Estado:", readOnly(ticket.statusLabel()),
                "Prioridade:", priorityCombo,
                "Técnico responsável:", technicianField,
                "Fechado em:", readOnly(ticket.resolvedAt() == null
                        ? "—" : ticket.resolvedAt().format(CRMPanel.DATE_FMT)),
                "Nota de fecho:", readOnly(ticket.closingNote() == null ? "—" : ticket.closingNote()),
                "Descrição:", descScroll);

        ModernFormDialog dlg = new ModernFormDialog(UIHelper.mainWindow,
                "Pedido #" + ticket.id(), "fas-headset", ticket.subject(), form)
                .setConfirmButton("Gravar Atribuição", "fas-save");

        boolean terminal = "RESOLVED".equals(ticket.status()) || "CANCELLED".equals(ticket.status());
        if (!SignedInUser.canChangeRecords()) {
            // A seller only consults requests (SellerWritePolicy): no assignment, no status change.
            priorityCombo.setEnabled(false);
            UIHelper.setReadOnly(technicianField, true);
            dlg.setConfirmVisible(false).setCancelButton("Fechar", "fas-times").showDialog();
            return;
        }
        if ("OPEN".equals(ticket.status())) {
            dlg.addActionButton(statusButton(dlg, ticket, "Assumir", "fas-user-check",
                    "IN_PROGRESS", false, UIHelper.createSecondaryButton("Assumir")));
        }
        if (!terminal) {
            dlg.addActionButton(statusButton(dlg, ticket, "Resolver", "fas-check",
                    "RESOLVED", false, UIHelper.createSuccessButton("Resolver")));
            dlg.addActionButton(statusButton(dlg, ticket, "Anular", "fas-ban",
                    "CANCELLED", true, UIHelper.createDangerButton("Anular")));
        } else {
            dlg.addActionButton(statusButton(dlg, ticket, "Reabrir", "fas-undo",
                    "OPEN", false, UIHelper.createSecondaryButton("Reabrir")));
        }

        dlg.setOnSaveAsync(() -> {
            UpdateTicketRequest request = new UpdateTicketRequest(
                    priorityName(priorityCombo), technicianField.getText().trim());
            return () -> crmApiClient.updateTicket(ticket.id(), request);
        });

        if (dlg.showDialog()) {
            owner.refreshData();
        }
    }

    /**
     * Status transition button. {@code needsNote} asks for the reason before firing — voiding without a
     * reason is refused by the server, and it is better to ask than to show the error afterwards.
     */
    private ModernButton statusButton(ModernFormDialog dlg, SupportTicketDTO ticket, String label,
                                      String icon, String targetStatus, boolean needsNote,
                                      ModernButton button) {
        button.setIcon(UIHelper.icon(icon, 14));
        button.addActionListener(e -> {
            String note = null;
            if (needsNote) {
                note = UIHelper.promptRequiredText(label, "fas-ban", "Pedido #" + ticket.id(),
                        "Motivo da anulação:");
                if (note == null) return;
            } else if ("RESOLVED".equals(targetStatus)) {
                note = ModernMessageDialog.prompt(UIHelper.mainWindow, FeedbackType.INFO, label,
                        "Nota de fecho (opcional):", "", false);
                if (note == null) return;                       // cancelou
            }

            ChangeTicketStatusRequest request = new ChangeTicketStatusRequest(targetStatus, note);
            UIHelper.runWithProgress(owner, "A actualizar o pedido…",
                    () -> crmApiClient.changeTicketStatus(ticket.id(), request),
                    updated -> {
                        dlg.close();
                        owner.showSuccess("Pedido #" + ticket.id() + " ficou em '" + updated.statusLabel() + "'.");
                        owner.refreshData();
                    },
                    error -> owner.showNotice(FeedbackType.ERROR, "Não foi possível actualizar o pedido", error.getMessage()));
        });
        return button;
    }

    private String priorityName(JComboBox<String> combo) {
        int index = Math.max(0, combo.getSelectedIndex());
        return PRIORITY_NAMES[index];
    }

    private static JTextField readOnly(String value) {
        JTextField f = new JTextField(value == null ? "" : value);
        UIHelper.styleTextField(f);
        UIHelper.setReadOnly(f, true);
        return f;
    }
}
