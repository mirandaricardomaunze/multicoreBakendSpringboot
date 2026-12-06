package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.desktop.client.HRApiClient;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.hr.dto.CreateVacationRequest;
import mz.multicore.erp.modules.hr.dto.PayslipDTO;
import mz.multicore.erp.modules.hr.dto.VacationDTO;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Employee self-service (decision 2026-12-03): the signed-in person sees their own payslips and vacation requests and
 * asks for vacations. The server limits every list to the employee linked to the account.
 */
public final class MySelfServiceDialog extends JDialog {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final HRApiClient hrApiClient;
    private final JPanel root;
    private final DefaultTableModel payslips = readOnlyModel("Recibo", "Período", "Bruto (MT)", "Descontos (MT)", "Líquido (MT)", "Estado");
    private final DefaultTableModel vacations = readOnlyModel("Início", "Fim", "Dias úteis", "Estado", "Decidido por");

    public MySelfServiceDialog(Window owner, HRApiClient hrApiClient) {
        super(owner, "Os meus recibos e férias", ModalityType.APPLICATION_MODAL);
        this.hrApiClient = hrApiClient;
        setSize(820, 520);
        setLocationRelativeTo(owner);

        root = DialogChrome.frame("fas-id-badge", "Os meus recibos e férias",
                "Os seus recibos de salário e os seus pedidos de férias.", null, null);
        JTabbedPane tabs = new JTabbedPane();
        UIHelper.styleTabbedPaneMulticore(tabs);
        tabs.addTab("Recibos de salário", UIHelper.icon("fas-file-invoice-dollar", 14, UIHelper.ACCENT), table(payslips));
        tabs.addTab("Férias", UIHelper.icon("fas-umbrella-beach", 14, UIHelper.ACCENT_CYAN), table(vacations));
        root.add(tabs, BorderLayout.CENTER);

        ModernButton request = ButtonStyles.main(UIHelper.createSuccessButton("Pedir Férias"));
        request.setIcon(UIHelper.icon("fas-plus", 14));
        request.addActionListener(e -> requestVacation());
        ModernButton close = ButtonStyles.secondary(UIHelper.createSecondaryButton("Fechar"));
        close.addActionListener(e -> dispose());
        root.add(DialogChrome.footerWithNote(null, close, request), BorderLayout.SOUTH);
        setContentPane(root);
        load();
    }

    private void load() {
        UIHelper.loadAsync(root, () -> new Data(hrApiClient.getAllPayslips(), hrApiClient.getAllVacations()), data -> {
            payslips.setRowCount(0);
            for (PayslipDTO p : data.payslips()) {
                payslips.addRow(new Object[]{p.payslipNumber(), String.format("%02d/%d", p.month(), p.year()),
                        DisplayNumbers.money(p.grossPay()), DisplayNumbers.money(p.totalDeductions()),
                        DisplayNumbers.money(p.netPay()), p.status()});
            }
            vacations.setRowCount(0);
            for (VacationDTO v : data.vacations()) {
                vacations.addRow(new Object[]{v.startDate().format(DAY), v.endDate().format(DAY), v.totalDays(), v.status(),
                        v.decisionBy() == null ? "—" : v.decisionBy()});
            }
        }, error -> UserErrors.toast(root, "carregar os seus recibos e férias", error));
    }

    private void requestVacation() {
        DateField start = new DateField(LocalDate.now().plusDays(7));
        DateField end = new DateField(LocalDate.now().plusDays(21));
        JTextField notes = new JTextField();
        UIHelper.styleTextField(notes);
        JPanel form = UIHelper.createDialogForm("Data de início:", start, "Data de fim:", end, "Observações:", notes);
        boolean confirmed = new ModernFormDialog(this, "Pedir Férias", "fas-umbrella-beach",
                "O pedido segue para aprovação do gestor.", form).setConfirmButton("Enviar Pedido", "fas-paper-plane").showDialog();
        if (!confirmed) return;
        // employeeId null: the server resolves the employee linked to this account.
        CreateVacationRequest request = new CreateVacationRequest(null, start.value(), end.value(), start.value().getYear(),
                notes.getText().isBlank() ? null : notes.getText().trim());
        UIHelper.loadAsync(root, () -> hrApiClient.submitVacation(request), created -> {
            ToastManager.success(root, "Pedido de férias enviado para aprovação.");
            load();
        }, error -> UserErrors.toast(root, "enviar o pedido de férias", error));
    }

    private static JComponent table(DefaultTableModel model) {
        JTable table = new JTable(model);
        UIHelper.styleTable(table);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        return scroll;
    }

    private static DefaultTableModel readOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private record Data(List<PayslipDTO> payslips, List<VacationDTO> vacations) {}
}
