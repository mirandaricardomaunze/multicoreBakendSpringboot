package mz.multicore.erp.gui;

import mz.multicore.erp.gui.components.DialogChrome;
import mz.multicore.erp.gui.components.UserErrors;
import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.gui.components.Typography;
import mz.multicore.erp.gui.components.ButtonStyles;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.client.HRApiClient;
import mz.multicore.erp.desktop.client.QualityApiClient;
import mz.multicore.erp.gui.components.DateField;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.ModernButton;
import mz.multicore.erp.gui.components.ModernPanel;
import mz.multicore.erp.gui.components.NotesArea;
import mz.multicore.erp.gui.components.PrintPreviewDialog;
import mz.multicore.erp.gui.components.ToastManager;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.hr.dto.EmployeeDTO;
import mz.multicore.erp.modules.quality.dto.EquipmentAssignmentRequest;
import mz.multicore.erp.modules.quality.dto.EquipmentDTO;
import mz.multicore.erp.modules.quality.dto.PeriodUnit;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class QualityAssignmentDialog extends JDialog {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final QualityApiClient qualityApiClient;
    private final HRApiClient hrApiClient;
    private final Runnable onSuccess;

    private final JComboBox<EmployeeDTO> employeeCombo = new JComboBox<>();
    private final JComboBox<EquipmentDTO> equipmentCombo = new JComboBox<>();
    private final DateField assignedDateField = new DateField(LocalDate.now());
    /** Validade: vem calculada pelo período do equipamento e pode ser alterada à mão. */
    private final DateField expiryDateField = new DateField();
    private final JLabel expiryHintLabel = new JLabel(" ");
    private boolean expiryEditedByUser;
    private boolean settingExpiry;
    private final JSpinner quantitySpinner = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
    private final JTextField sizeOrSpecField = new JTextField();
    private final JTextField serialNumberField = new JTextField();
    private final JTextArea notesArea = new JTextArea();
    private final JCheckBox printSheetCheck = new JCheckBox("Imprimir Termo de Entrega (EPI) após gravar", true);

    private List<EmployeeDTO> employees = new ArrayList<>();
    private List<EquipmentDTO> equipments = new ArrayList<>();

    public QualityAssignmentDialog(Window owner, QualityApiClient qualityApiClient, HRApiClient hrApiClient, Runnable onSuccess) {
        this(owner, qualityApiClient, hrApiClient, onSuccess, null, null);
    }

    public QualityAssignmentDialog(Window owner, QualityApiClient qualityApiClient, HRApiClient hrApiClient, Runnable onSuccess,
                                   List<EquipmentDTO> presetEquipments, List<EmployeeDTO> presetEmployees) {
        super(owner, "Atribuir Equipamento / EPI a Trabalhador", ModalityType.APPLICATION_MODAL);
        this.qualityApiClient = qualityApiClient;
        this.hrApiClient = hrApiClient;
        this.onSuccess = onSuccess;

        initComponents();

        if (presetEquipments != null) {
            this.equipments = presetEquipments;
            for (EquipmentDTO eq : presetEquipments) equipmentCombo.addItem(eq);
        }
        if (presetEmployees != null) {
            this.employees = presetEmployees;
            for (EmployeeDTO emp : presetEmployees) employeeCombo.addItem(emp);
        }

        if ((presetEquipments == null || presetEquipments.isEmpty()) && (hrApiClient != null || qualityApiClient != null)) {
            loadData();
        }
    }

    private void initComponents() {
        getContentPane().setBackground(UIHelper.BG_DARK);

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(false);

        // Estilos
        UIHelper.styleComboBox(employeeCombo);
        UIHelper.styleComboBox(equipmentCombo);
        UIHelper.styleTextField(assignedDateField);
        UIHelper.styleTextField(sizeOrSpecField);
        UIHelper.styleTextField(serialNumberField);

        sizeOrSpecField.putClientProperty("JTextField.placeholderText", "Ex: Tam. 42, XL, L, 50mm...");
        serialNumberField.putClientProperty("JTextField.placeholderText", "Ex: Lote ou Nº de série do fabricante (opcional)");

        UIHelper.styleTextField(expiryDateField);
        expiryHintLabel.setFont(Typography.CAPTION);
        expiryHintLabel.setForeground(UIHelper.TEXT_MUTED);
        expiryDateField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { onExpiryEdited(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { onExpiryEdited(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { onExpiryEdited(); }
        });
        JPanel expiryPanel = new JPanel(new BorderLayout(0, 2));
        expiryPanel.setOpaque(false);
        expiryPanel.add(expiryDateField, BorderLayout.CENTER);
        expiryPanel.add(expiryHintLabel, BorderLayout.SOUTH);

        JScrollPane notesScroll = NotesArea.wrap(notesArea);

        employeeCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object val, int idx, boolean isSel, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, val, idx, isSel, cellHasFocus);
                if (val instanceof EmployeeDTO emp) {
                    setText(emp.name() + (emp.department() != null ? " (" + emp.department() + ")" : ""));
                } else if (val == null) {
                    setText("- Seleccione o Colaborador -");
                }
                return this;
            }
        });

        equipmentCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object val, int idx, boolean isSel, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, val, idx, isSel, cellHasFocus);
                if (val instanceof EquipmentDTO eq) {
                    setText(eq.code() + " - " + eq.name() + " [Validade: " + eq.periodValue() + " " + eq.periodUnitLabel() + "]");
                } else if (val == null) {
                    setText(equipments.isEmpty() ? "- Nenhum equipamento registado (clique [+] para criar) -" : "- Seleccione o Equipamento -");
                }
                return this;
            }
        });

        JPanel eqComboPanel = new JPanel(new BorderLayout(6, 0));
        eqComboPanel.setOpaque(false);
        eqComboPanel.add(equipmentCombo, BorderLayout.CENTER);

        JButton addEqBtn = new JButton(UIHelper.icon("fas-plus", 12, UIHelper.ACCENT_BLUE));
        addEqBtn.setToolTipText("Registar novo equipamento no catálogo");
        addEqBtn.setPreferredSize(new Dimension(34, UIHelper.FORM_CONTROL_HEIGHT));
        addEqBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addEqBtn.addActionListener(e -> {
            QualityEquipmentFormDialog eqDialog = new QualityEquipmentFormDialog(this, qualityApiClient, null, this::loadData);
            eqDialog.setVisible(true);
        });
        eqComboPanel.add(addEqBtn, BorderLayout.EAST);

        equipmentCombo.addActionListener(e -> { expiryEditedByUser = false; updateCalculatedExpiry(); });
        assignedDateField.addActionListener(e -> updateCalculatedExpiry());
        assignedDateField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { updateCalculatedExpiry(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { updateCalculatedExpiry(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { updateCalculatedExpiry(); }
        });

        ModernPanel card = new ModernPanel(14);
        card.setLayout(new GridBagLayout());
        card.setBorder(BorderFactory.createEmptyBorder(Spacing.LG, Spacing.LG, Spacing.LG, Spacing.LG));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 6, 6, 6);
        g.fill = GridBagConstraints.HORIZONTAL;

        JPanel qtyAndSpecPanel = new JPanel(new GridBagLayout());
        qtyAndSpecPanel.setOpaque(false);
        GridBagConstraints qg = new GridBagConstraints();
        qg.fill = GridBagConstraints.HORIZONTAL;
        qg.insets = new Insets(0, 0, 0, 8);

        qg.gridx = 0; qg.weightx = 0.22;
        quantitySpinner.setPreferredSize(new Dimension(75, UIHelper.FORM_CONTROL_HEIGHT));
        qtyAndSpecPanel.add(quantitySpinner, qg);

        qg.gridx = 1; qg.weightx = 0.28;
        JLabel specLbl = new JLabel("Tamanho / Calibre:");
        specLbl.setFont(Typography.EMPHASIS);
        specLbl.setForeground(UIHelper.TEXT_LIGHT);
        qtyAndSpecPanel.add(specLbl, qg);

        qg.gridx = 2; qg.weightx = 0.50;
        qg.insets = new Insets(0, 0, 0, 0);
        qtyAndSpecPanel.add(sizeOrSpecField, qg);

        int row = 0;
        addFormRow(card, g, row++, "Colaborador (RH):", employeeCombo);
        addFormRow(card, g, row++, "Equipamento a Atribuir:", eqComboPanel);
        addFormRow(card, g, row++, "Data de Entrega:", assignedDateField);
        addFormRow(card, g, row++, "Validade até:", expiryPanel);
        addFormRow(card, g, row++, "Quantidade & Tamanho:", qtyAndSpecPanel);
        addFormRow(card, g, row++, "Nº Série (se aplicável):", serialNumberField);
        g.anchor = GridBagConstraints.NORTHWEST;
        addFormRow(card, g, row++, "Observações da Entrega:", notesScroll);
        g.anchor = GridBagConstraints.CENTER;

        printSheetCheck.setOpaque(false);
        addFormRow(card, g, row++, "", printSheetCheck);

        content.add(card);

        ModernButton cancelBtn = ButtonStyles.cancelButton();
        cancelBtn.addActionListener(e -> dispose());
        ModernButton saveBtn = ButtonStyles.main(UIHelper.createPrimaryButton("Gravar Atribuição"));
        saveBtn.addActionListener(e -> save());

        setContentPane(DialogChrome.frame("fas-hard-hat", getTitle(),
                "Entrega de equipamento de protecção a um trabalhador; a validade vem calculada e pode ser alterada.", content, DialogChrome.footer(cancelBtn, saveBtn)));

        pack();
        UIHelper.applyStandardModalBounds(this, 580, 560);
    }

    private void addFormRow(JPanel p, GridBagConstraints g, int row, String labelText, Component field) {
        g.gridx = 0;
        g.gridy = row;
        g.weightx = 0.35;
        JLabel lbl = new JLabel(labelText);
        lbl.setFont(Typography.BODY_BOLD);
        lbl.setForeground(UIHelper.TEXT_LIGHT);
        p.add(lbl, g);

        g.gridx = 1;
        g.weightx = 0.65;
        p.add(field, g);
    }

    private void loadData() {
        Long companyId = CurrentUserContext.findCurrentCompanyId();
        if (companyId == null) companyId = 1L;
        final Long cid = companyId;

        UIHelper.runWithProgress(this, "A carregar colaboradores e equipamentos...", () -> {
            List<EmployeeDTO> emps = hrApiClient != null ? hrApiClient.getAllEmployees() : List.of();
            List<EquipmentDTO> eqs = qualityApiClient != null ? qualityApiClient.listActiveEquipments(cid) : List.of();
            return new Object[]{emps, eqs};
        }, res -> {
            Object[] data = (Object[]) res;
            employees = (List<EmployeeDTO>) data[0];
            equipments = (List<EquipmentDTO>) data[1];

            employeeCombo.removeAllItems();
            for (EmployeeDTO emp : employees) {
                employeeCombo.addItem(emp);
            }

            equipmentCombo.removeAllItems();
            for (EquipmentDTO eq : equipments) {
                equipmentCombo.addItem(eq);
            }
            updateCalculatedExpiry();
        }, err -> {
            UserErrors.toast(this, "carregar dados", err);
        });
    }

    /** Preenche a validade pelo período do equipamento, salvo se o utilizador já a escreveu à mão. */
    private void updateCalculatedExpiry() {
        EquipmentDTO eq = (EquipmentDTO) equipmentCombo.getSelectedItem();
        if (eq == null) {
            expiryHintLabel.setText("Seleccione o equipamento para calcular a validade.");
            return;
        }
        LocalDate date = assignedDateField.getDate();
        if (date == null) date = LocalDate.now();
        LocalDate calculated = calculateExpiryDate(date, eq.periodValue(), eq.periodUnit());
        String period = eq.periodValue() + " " + eq.periodUnitLabel();
        if (!expiryEditedByUser && calculated != null) {
            settingExpiry = true;
            try { expiryDateField.setDate(calculated); } finally { settingExpiry = false; }
        }
        LocalDate chosen = expiryDateField.getDate();
        expiryHintLabel.setText(chosen != null && chosen.equals(calculated)
                ? "Calculada: " + period + " após a entrega."
                : "Definida à mão (o equipamento prevê " + period + ": " + (calculated == null ? "-" : calculated.format(DATE_FMT)) + ").");
    }

    private void onExpiryEdited() {
        if (settingExpiry) return;
        expiryEditedByUser = true;
        updateCalculatedExpiry();
    }

    public static LocalDate calculateExpiryDate(LocalDate assignedDate, int periodValue, PeriodUnit periodUnit) {
        if (assignedDate == null) return null;
        if (periodUnit == null || periodUnit == PeriodUnit.MONTHS) {
            return assignedDate.plusMonths(periodValue);
        } else {
            return assignedDate.plusDays(periodValue);
        }
    }

    private void save() {
        EmployeeDTO emp = (EmployeeDTO) employeeCombo.getSelectedItem();
        EquipmentDTO eq = (EquipmentDTO) equipmentCombo.getSelectedItem();

        if (emp == null) {
            ToastManager.show(this, FeedbackType.WARNING, "Por favor seleccione um colaborador.");
            employeeCombo.requestFocus();
            return;
        }
        if (eq == null) {
            ToastManager.show(this, FeedbackType.WARNING, "Por favor seleccione o equipamento a atribuir.");
            equipmentCombo.requestFocus();
            return;
        }

        LocalDate delivery = assignedDateField.getDate();
        if (delivery == null) {
            ToastManager.show(this, FeedbackType.WARNING, "Seleccione uma data de entrega válida no calendário.");
            assignedDateField.requestFocus();
            return;
        }

        LocalDate expiry = expiryDateField.getDate();
        if (expiry == null) {
            ToastManager.show(this, FeedbackType.WARNING, "Indique a data de validade do equipamento.");
            expiryDateField.requestFocus();
            return;
        }
        if (!expiry.isAfter(delivery)) {
            ToastManager.show(this, FeedbackType.WARNING, "A validade deve ser posterior à data de entrega.");
            expiryDateField.requestFocus();
            return;
        }

        Long companyId = CurrentUserContext.findCurrentCompanyId();
        if (companyId == null) companyId = 1L;
        final Long cid = companyId;
        int qty = ((Number) quantitySpinner.getValue()).intValue();
        String size = sizeOrSpecField.getText().trim();
        String sn = serialNumberField.getText().trim();
        String notes = notesArea.getText().trim();

        EquipmentAssignmentRequest req = new EquipmentAssignmentRequest(
                companyId, eq.id(), emp.id(), delivery, qty, size, sn, notes, expiry
        );

        if (qualityApiClient == null) {
            dispose();
            if (onSuccess != null) onSuccess.run();
            return;
        }

        Window parent = getOwner();
        boolean print = printSheetCheck.isSelected();

        UIHelper.runWithProgress(this, "A registar atribuição...", () -> {
            return qualityApiClient.assignEquipment(req);
        }, saved -> {
            dispose();
            if (onSuccess != null) onSuccess.run();
            if (print) {
                UIHelper.runWithProgress(parent, "A gerar Termo de Entrega em PDF...", () -> {
                    return qualityApiClient.getDeliverySheetPdf(saved.id(), cid);
                }, pdf -> {
                    PrintPreviewDialog.show(parent, pdf, "termo-entrega-" + saved.id(), "Termo de Entrega de Equipamento / EPI");
                }, err -> UserErrors.toast(parent, "gerar Termo de Entrega", err));
            }
        }, err -> {
            UserErrors.toast(this, "atribuir", err);
        });
    }
}
