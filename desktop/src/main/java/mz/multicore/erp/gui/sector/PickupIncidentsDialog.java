package mz.multicore.erp.gui.sector;

import mz.multicore.erp.desktop.client.PickupApiClient;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.pickup.dto.EligibleInvoiceDTO;
import mz.multicore.erp.modules.pickup.dto.PickupAccountSummaryDTO;
import mz.multicore.erp.modules.pickup.dto.PickupContingencyIncidentDTO;
import mz.multicore.erp.modules.pickup.dto.PickupContingencyIncidentLineDTO;
import mz.multicore.erp.modules.pickup.dto.ResolvePickupIncidentRequest;
import mz.multicore.erp.modules.pickup.model.PickupIncidentResolution;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Management screen for provisional pickup slips the server refused at synchronisation (SA-C20 §3.4,
 * {@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md}): the "Para rever" list, the detail of the selected slip
 * (who collected, articles, refusal reason) and the three outcomes — accept, charge the difference on a new
 * invoice of the same client, or void — always with a note. The server enforces the rules and the profiles
 * (ADMIN/MANAGER); this view only collects the decision.
 */
final class PickupIncidentsDialog {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String[] INCIDENT_COLUMNS = {"Chave", "Emitido sem ligação", "Cliente", "Fatura", "Emitido por", "Estado", "Motivo"};
    private static final String[] LINE_COLUMNS = {"Código", "Artigo", "Unid.", "Quantidade"};

    /** Invoice of the same client that can take the material in excess ("Cobrar a diferença"). */
    record InvoiceOption(Long invoiceId, String invoiceNumber, LocalDate invoiceDate) {
        String label() {
            return invoiceNumber + (invoiceDate == null ? "" : "  ·  " + UIHelper.formatDate(invoiceDate));
        }

        @Override public String toString() { return label(); }
    }

    /** What the screen needs from the server. */
    interface Source {
        List<PickupContingencyIncidentDTO> reviewNeeded(Long companyId);

        List<InvoiceOption> invoiceOptions(Long companyId, PickupContingencyIncidentDTO incident);

        PickupContingencyIncidentDTO resolve(Long incidentId, ResolvePickupIncidentRequest request);
    }

    /** What the screen asks the manager; {@code null} means the manager gave up. */
    interface Prompts {
        String note(String title, String subtitle);

        InvoiceOption invoice(String subtitle, List<InvoiceOption> options);
    }

    /** Runs server calls away from the interface thread (production) or straight away (tests). */
    interface Async {
        <T> void run(JComponent scope, Callable<T> task, Consumer<T> done, Consumer<Throwable> failed);
    }

    private final Source source;
    private final Prompts prompts;
    private final Async async;
    private final Long companyId;
    private final Runnable onChanged;
    private final InlineFeedbackPanel feedback = new InlineFeedbackPanel();
    private final DefaultTableModel incidentModel = PickupsPanel.readOnly(INCIDENT_COLUMNS);
    private final JTable incidentTable = new JTable(incidentModel);
    private final DefaultTableModel lineModel = PickupsPanel.readOnly(LINE_COLUMNS);
    private final JTable lineTable = new JTable(lineModel);
    private final JLabel detailMeta = new JLabel(" ");
    private final ModernButton acceptBtn = UIHelper.createSuccessButton("Aceitar");
    private final ModernButton chargeBtn = UIHelper.createPrimaryButton("Cobrar Diferença");
    private final ModernButton voidBtn = UIHelper.createDangerButton("Anular");
    private final List<PickupContingencyIncidentDTO> incidents = new ArrayList<>();
    private JComponent root;

    private PickupIncidentsDialog(Source source, Prompts prompts, Async async, Long companyId, Runnable onChanged) {
        this.source = source;
        this.prompts = prompts;
        this.async = async;
        this.companyId = companyId;
        this.onChanged = onChanged == null ? () -> { } : onChanged;
    }

    /** Opens the management list; {@code onChanged} runs after each decision so the caller refreshes its counter. */
    static void show(PickupApiClient api, Long companyId, Runnable onChanged) {
        PickupIncidentsDialog view = new PickupIncidentsDialog(source(api), new ModalPrompts(), UIHelper::loadAsync,
                companyId, onChanged);
        new ModernFormDialog(UIHelper.mainWindow, "Talões para Rever", "fas-exclamation-triangle",
                "Talões provisórios recusados ao sincronizar", view.build())
                .asReadOnly("Fechar")
                .showDialog();
    }

    static JComponent content(Source source, Prompts prompts, Async async, Long companyId, Runnable onChanged) {
        return new PickupIncidentsDialog(source, prompts, async, companyId, onChanged).build();
    }

    static Source source(PickupApiClient api) {
        return new Source() {
            @Override public List<PickupContingencyIncidentDTO> reviewNeeded(Long companyId) {
                return api.reviewNeededIncidents(companyId);
            }

            @Override public List<InvoiceOption> invoiceOptions(Long companyId, PickupContingencyIncidentDTO incident) {
                return PickupIncidentsDialog.invoiceOptions(incident, api.accounts(companyId),
                        api.eligibleInvoices(companyId, incident.clientName()));
            }

            @Override public PickupContingencyIncidentDTO resolve(Long incidentId, ResolvePickupIncidentRequest request) {
                return api.resolveIncident(incidentId, request);
            }
        };
    }

    /**
     * Invoices of the same client, other than the slip's own, that can take the difference: open pickup accounts
     * first, then realised invoices not yet registered. The server re-checks the client and the balance (§3.4).
     */
    static List<InvoiceOption> invoiceOptions(PickupContingencyIncidentDTO incident, List<PickupAccountSummaryDTO> accounts,
                                              List<EligibleInvoiceDTO> eligible) {
        Map<Long, InvoiceOption> out = new LinkedHashMap<>();
        for (PickupAccountSummaryDTO a : accounts == null ? List.<PickupAccountSummaryDTO>of() : accounts) {
            if (!"OPEN".equals(a.status()) || Objects.equals(a.id(), incident.accountId())) continue;
            if (!sameClient(incident.clientName(), a.clientName()) || Objects.equals(a.invoiceNumber(), incident.invoiceNumber())) continue;
            out.putIfAbsent(a.invoiceId(), new InvoiceOption(a.invoiceId(), a.invoiceNumber(), a.invoiceDate()));
        }
        for (EligibleInvoiceDTO i : eligible == null ? List.<EligibleInvoiceDTO>of() : eligible) {
            if (!sameClient(incident.clientName(), i.clientName()) || Objects.equals(i.invoiceNumber(), incident.invoiceNumber())) continue;
            out.putIfAbsent(i.invoiceId(), new InvoiceOption(i.invoiceId(), i.invoiceNumber(), i.invoiceDate()));
        }
        return List.copyOf(out.values());
    }

    private static boolean sameClient(String a, String b) {
        return a != null && b != null && a.trim().toLowerCase(Locale.ROOT).equals(b.trim().toLowerCase(Locale.ROOT));
    }

    // ─── Layout ─────────────────────────────────────────────────────────────────

    private JComponent build() {
        UIHelper.styleTable(incidentTable);
        incidentTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        incidentTable.getColumnModel().getColumn(5).setCellRenderer(TableCellRenderers.status());
        incidentTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) showSelected();
        });
        JScrollPane incidentScroll = new JScrollPane(incidentTable);
        UIHelper.styleScrollPane(incidentScroll);
        TableEmptyState.install(incidentScroll);
        incidentScroll.setPreferredSize(new Dimension(860, 220));

        acceptBtn.setIcon(UIHelper.icon("fas-check", 14));
        acceptBtn.setToolTipText("Emite o talão LV agora na mesma conta, se o saldo actual chegar");
        acceptBtn.addActionListener(e -> decide(PickupIncidentResolution.ACCEPTED));
        chargeBtn.setIcon(UIHelper.icon("fas-file-invoice-dollar", 14));
        chargeBtn.setToolTipText("O excesso fica na conta de outra fatura emitida do mesmo cliente");
        chargeBtn.addActionListener(e -> decide(PickupIncidentResolution.CHARGED_DIFFERENCE));
        voidBtn.setIcon(UIHelper.icon("fas-ban", 14));
        voidBtn.setToolTipText("Fecha sem talão: o material não saiu, ou a perda é tratada à parte");
        voidBtn.addActionListener(e -> decide(PickupIncidentResolution.VOIDED));
        ModernButton refreshBtn = UIHelper.createRefreshButton(this::reload);

        ModernPanel listCard = new ModernPanel(14);
        listCard.setLayout(new BorderLayout(0, 8));
        listCard.setBorder(new EmptyBorder(Spacing.SM, Spacing.SM, Spacing.SM, Spacing.SM));
        listCard.add(ResponsiveSupport.cardTop("Para rever", null, refreshBtn), BorderLayout.NORTH);
        listCard.add(incidentScroll, BorderLayout.CENTER);

        UIHelper.styleTable(lineTable);
        lineTable.getColumnModel().getColumn(3).setCellRenderer(TableCellRenderers.quantity());
        JScrollPane lineScroll = new JScrollPane(lineTable);
        UIHelper.styleScrollPane(lineScroll);
        TableEmptyState.install(lineScroll);
        lineScroll.setPreferredSize(new Dimension(860, 140));
        detailMeta.setFont(Typography.BODY);
        detailMeta.setForeground(UIHelper.TEXT_MUTED);

        ModernPanel detailCard = new ModernPanel(14);
        detailCard.setLayout(new BorderLayout(0, 8));
        detailCard.setBorder(new EmptyBorder(Spacing.SM, Spacing.SM, Spacing.SM, Spacing.SM));
        detailCard.add(ResponsiveSupport.cardTop("Detalhe do talão", null, voidBtn, chargeBtn, acceptBtn), BorderLayout.NORTH);
        JPanel detailBody = new JPanel(new BorderLayout(0, 8));
        detailBody.setOpaque(false);
        detailBody.add(detailMeta, BorderLayout.NORTH);
        detailBody.add(lineScroll, BorderLayout.CENTER);
        detailCard.add(detailBody, BorderLayout.CENTER);

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);
        body.add(feedback, BorderLayout.NORTH);
        JPanel cards = new JPanel(new GridLayout(2, 1, 0, 10));
        cards.setOpaque(false);
        cards.add(listCard);
        cards.add(detailCard);
        body.add(cards, BorderLayout.CENTER);
        root = body;
        syncButtons();
        reload();
        return body;
    }

    // ─── Data ───────────────────────────────────────────────────────────────────

    private void reload() {
        Long keep = selectedId();
        async.run(root, () -> source.reviewNeeded(companyId), loaded -> apply(loaded, keep),
                error -> feedback.show(FeedbackType.ERROR, "Não foi possível carregar os talões para rever",
                        UserErrors.message("carregar os talões para rever", error), "Tentar novamente", this::reload));
    }

    private void apply(List<PickupContingencyIncidentDTO> loaded, Long keepId) {
        incidents.clear();
        incidents.addAll(loaded == null ? List.of() : loaded);
        incidentModel.setRowCount(0);
        for (PickupContingencyIncidentDTO i : incidents) {
            incidentModel.addRow(new Object[]{i.requestKey(), dateTime(i), i.clientName(), i.invoiceNumber(),
                    i.offlineIssuedBy(), i.statusLabel(), i.reason()});
        }
        for (int r = 0; r < incidents.size() && keepId != null; r++) {
            if (!keepId.equals(incidents.get(r).id())) continue;
            int view = incidentTable.convertRowIndexToView(r);
            if (view >= 0) incidentTable.setRowSelectionInterval(view, view);
        }
        showSelected();
    }

    private void showSelected() {
        PickupContingencyIncidentDTO selected = selected();
        lineModel.setRowCount(0);
        if (selected == null) {
            detailMeta.setText("Escolha um talão da lista para ver o que saiu e decidir.");
        } else {
            detailMeta.setText(detailText(selected));
            for (PickupContingencyIncidentLineDTO line : selected.lines()) {
                lineModel.addRow(new Object[]{line.productSku(), line.productName(), PickupsPanel.unit(line.unitCode()), line.quantity()});
            }
        }
        syncButtons();
    }

    private static String detailText(PickupContingencyIncidentDTO i) {
        return "<html>Levantado por <b>" + escape(i.collectorName()) + "</b>"
                + (blank(i.collectorDocument()) ? "" : "  ·  documento " + escape(i.collectorDocument()))
                + (blank(i.vehiclePlate()) ? "" : "  ·  viatura " + escape(i.vehiclePlate()))
                + "<br>Motivo da recusa: " + escape(i.reason())
                + (blank(i.notes()) ? "" : "<br>Notas: " + escape(i.notes())) + "</html>";
    }

    // ─── Decisions ──────────────────────────────────────────────────────────────

    private void decide(PickupIncidentResolution decision) {
        PickupContingencyIncidentDTO incident = selected();
        if (incident == null) return;
        if (decision == PickupIncidentResolution.CHARGED_DIFFERENCE) {
            async.run(root, () -> source.invoiceOptions(companyId, incident), options -> chooseInvoice(incident, options),
                    error -> feedback.show(FeedbackType.ERROR, "Não foi possível procurar as faturas do cliente",
                            UserErrors.message("procurar as faturas do cliente", error), null, null));
            return;
        }
        askNoteAndResolve(incident, decision, null);
    }

    private void chooseInvoice(PickupContingencyIncidentDTO incident, List<InvoiceOption> options) {
        if (options == null || options.isEmpty()) {
            feedback.show(FeedbackType.WARNING, "Sem fatura para cobrar a diferença", "O cliente " + incident.clientName()
                    + " não tem outra fatura emitida. Emita primeiro a fatura do material em excesso pelo circuito normal.",
                    null, null);
            return;
        }
        InvoiceOption invoice = prompts.invoice("Fatura de " + incident.clientName() + " que cobre o material em excesso", options);
        if (invoice != null) askNoteAndResolve(incident, PickupIncidentResolution.CHARGED_DIFFERENCE, invoice.invoiceId());
    }

    private void askNoteAndResolve(PickupContingencyIncidentDTO incident, PickupIncidentResolution decision, Long invoiceId) {
        String note = prompts.note(decision.label() + " · " + incident.requestKey(), subtitle(decision));
        if (note == null || note.isBlank()) return;
        ResolvePickupIncidentRequest request = new ResolvePickupIncidentRequest(companyId, decision, note.trim(), invoiceId);
        async.run(root, () -> source.resolve(incident.id(), request), resolved -> {
            ToastManager.success(root, "Talão provisório " + resolved.requestKey() + ": " + resolved.resolutionLabel()
                    + (blank(resolved.resolutionSlips()) ? "." : " (" + resolved.resolutionSlips() + ")."));
            feedback.clear();
            reload();
            onChanged.run();
        }, error -> feedback.show(FeedbackType.ERROR, "Não foi possível resolver o talão " + incident.requestKey(),
                UserErrors.message("resolver o talão", error), null, null));
    }

    private static String subtitle(PickupIncidentResolution decision) {
        return switch (decision) {
            case ACCEPTED -> "Emite o talão LV na mesma conta, se o saldo actual chegar.";
            case CHARGED_DIFFERENCE -> "Na conta original o que o saldo cobre; o resto na fatura escolhida.";
            case VOIDED -> "Fecha sem talão. Indique porque o material não saiu ou como a perda é tratada.";
        };
    }

    // ─── Support ────────────────────────────────────────────────────────────────

    private void syncButtons() {
        boolean selected = selected() != null;
        acceptBtn.setEnabled(selected);
        chargeBtn.setEnabled(selected);
        voidBtn.setEnabled(selected);
    }

    private PickupContingencyIncidentDTO selected() {
        int row = TableFilter.selectedModelRow(incidentTable);
        return row < 0 || row >= incidents.size() ? null : incidents.get(row);
    }

    private Long selectedId() {
        PickupContingencyIncidentDTO selected = selected();
        return selected == null ? null : selected.id();
    }

    private static String dateTime(PickupContingencyIncidentDTO i) {
        return i.offlineIssuedAt() == null ? "—" : DATE_TIME.format(i.offlineIssuedAt());
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static String escape(String value) {
        return value == null ? "—" : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** The manager's answers through the application's modal dialogs. */
    private static final class ModalPrompts implements Prompts {
        @Override public String note(String title, String subtitle) {
            return UIHelper.promptRequiredText(title, "fas-clipboard-check", subtitle, "Nota / motivo da decisão:");
        }

        @Override public InvoiceOption invoice(String subtitle, List<InvoiceOption> options) {
            JComboBox<InvoiceOption> combo = UIHelper.createComboBox(options.toArray(InvoiceOption[]::new), InvoiceOption::label);
            JPanel form = new JPanel(new BorderLayout(0, 6));
            form.setOpaque(false);
            JLabel label = new JLabel("Fatura emitida do mesmo cliente:");
            label.setForeground(UIHelper.TEXT_LIGHT);
            form.add(label, BorderLayout.NORTH);
            form.add(combo, BorderLayout.CENTER);
            ModernFormDialog dialog = new ModernFormDialog(UIHelper.mainWindow, "Cobrar Diferença", "fas-file-invoice-dollar",
                    subtitle, form).setConfirmButton("Escolher", "fas-check").setOnSave(() -> { });
            return dialog.showDialog() ? (InvoiceOption) combo.getSelectedItem() : null;
        }
    }
}
