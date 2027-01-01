package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.desktop.client.ApprovalApiClient;
import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.approvals.dto.ApprovalLimitsDTO;
import mz.multicore.erp.modules.approvals.dto.UpdateApprovalLimitsRequest;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

/**
 * The approval limits tab of the settings (decision 2027-01-01, PERMISSOES_PROFISSIONAIS_SPEC §6): up to the automatic
 * limit the approvals engine approves an order, or a seller's invoice, by itself; up to the manager's limit a manager
 * approves it, above that the administrator. A manager reads them; only the administrator changes them, so nobody raises
 * the limit of what they approve themselves. The server decides; this only hides what it would refuse.
 */
public class ApprovalLimitsPanel extends JPanel {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ApprovalApiClient approvalApiClient;
    private final MoneyField automaticField = new MoneyField();
    private final MoneyField managerField = new MoneyField();
    private final ModernButton saveBtn = UIHelper.createSuccessButton("Guardar");
    private final ModernButton baseBtn = UIHelper.createSecondaryButton("Repor limites de base");
    private final JLabel status = new JLabel();
    private ApprovalLimitsDTO current;

    public ApprovalLimitsPanel(ApprovalApiClient approvalApiClient) {
        this.approvalApiClient = approvalApiClient;
        setLayout(new BorderLayout(0, Spacing.LG));
        setBackground(UIHelper.BG_DARK);
        setBorder(new EmptyBorder(Spacing.LG, Spacing.LG, Spacing.LG, Spacing.LG));
        add(buildCard(), BorderLayout.NORTH);
        boolean admin = SignedInUser.isAdmin();
        for (JComponent c : new JComponent[]{automaticField, managerField, saveBtn, baseBtn}) c.setEnabled(admin);
        refresh();
    }

    private JComponent buildCard() {
        ModernPanel card = new ModernPanel(16);
        card.setLayout(new BorderLayout(0, Spacing.SM));
        card.setBorder(new EmptyBorder(Spacing.XL, Spacing.XL, Spacing.XL, Spacing.XL));
        card.add(new SectionHeader("Limites de Aprovação", "fas-balance-scale"), BorderLayout.NORTH);

        JLabel hint = new JLabel("<html>Valores totais com IVA. Uma encomenda, ou uma fatura de quem não pode aprovar faturas "
                + "(o Vendedor), é aprovada automaticamente até ao limite automático; acima dele aprova um Gestor até ao "
                + "limite do Gestor, e acima deste o Administrador. Os descontos acima de 10% pedem sempre um Gestor.</html>");
        hint.setFont(Typography.CAPTION);
        hint.setForeground(UIHelper.TEXT_MUTED);
        JPanel fields = new JPanel(new GridLayout(1, 2, Spacing.LG, 0));
        fields.setOpaque(false);
        fields.add(new FormField("Aprovação automática até (MT)", automaticField, true, null));
        fields.add(new FormField("Gestor aprova até (MT)", managerField, true, null));
        JPanel body = new JPanel(new BorderLayout(0, Spacing.SM));
        body.setOpaque(false);
        body.add(hint, BorderLayout.NORTH);
        body.add(fields, BorderLayout.CENTER);
        card.add(body, BorderLayout.CENTER);

        saveBtn.setIcon(UIHelper.icon("fas-save", 14));
        saveBtn.addActionListener(e -> save());
        baseBtn.setIcon(UIHelper.icon("fas-undo", 14));
        baseBtn.addActionListener(e -> showBase());
        status.setFont(Typography.CAPTION);
        status.setForeground(UIHelper.TEXT_MUTED);
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.add(status, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, Spacing.SM, 0));
        actions.setOpaque(false);
        actions.add(baseBtn);
        actions.add(saveBtn);
        footer.add(actions, BorderLayout.EAST);
        card.add(footer, BorderLayout.SOUTH);
        return card;
    }

    public void refresh() {
        UIHelper.loadAsync(this, approvalApiClient::getLimits, this::apply,
                error -> showError("carregar os limites de aprovação", error));
    }

    void apply(ApprovalLimitsDTO limits) {
        if (limits == null) return;
        current = limits;
        automaticField.setText(DisplayNumbers.money(limits.autoApproveLimit()));
        managerField.setText(DisplayNumbers.money(limits.managerLimit()));
        String origin = limits.companyDefined()
                ? "Definidos por " + (limits.updatedBy() == null ? "—" : limits.updatedBy())
                        + (limits.updatedAt() == null ? "" : " em " + WHEN.format(limits.updatedAt())) + "."
                : "A empresa usa os limites de base: " + DisplayNumbers.money(limits.baseAutoApproveLimit()) + " e "
                        + DisplayNumbers.money(limits.baseManagerLimit()) + " MT.";
        status.setText(SignedInUser.isAdmin() ? origin : origin + " Só o Administrador altera estes limites.");
    }

    private void showBase() {
        if (current == null) return;
        automaticField.setText(DisplayNumbers.money(current.baseAutoApproveLimit()));
        managerField.setText(DisplayNumbers.money(current.baseManagerLimit()));
    }

    private void save() {
        BigDecimal automatic;
        BigDecimal manager;
        try {
            automatic = automaticField.value();
            manager = managerField.value();
        } catch (IllegalArgumentException invalid) {
            return; // the field already shows what is wrong
        }
        if (manager.compareTo(automatic) < 0) {
            UIHelper.markFieldInvalid(managerField, "O limite do Gestor não pode ser inferior ao limite de aprovação automática.");
            return;
        }
        UIHelper.loadAsync(this, () -> approvalApiClient.updateLimits(new UpdateApprovalLimitsRequest(automatic, manager)), dto -> {
            apply(dto);
            ToastManager.show(this, FeedbackType.SUCCESS, "Limites de aprovação guardados.");
        }, error -> {
            if (!FieldErrors.showIfField(error)) showError("guardar os limites de aprovação", error);
        });
    }

    private void showError(String action, Throwable error) {
        ToastManager.show(this, FeedbackType.ERROR, "Não foi possível " + action + ": " + error.getMessage());
    }

    MoneyField automaticField() { return automaticField; }
    MoneyField managerField() { return managerField; }
    ModernButton saveButton() { return saveBtn; }
    JLabel status() { return status; }
}
