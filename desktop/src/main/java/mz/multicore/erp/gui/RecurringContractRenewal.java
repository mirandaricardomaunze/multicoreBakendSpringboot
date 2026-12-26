package mz.multicore.erp.gui;

import mz.multicore.erp.modules.recurring.dto.RecurringContractDTO;
import mz.multicore.erp.modules.recurring.model.BillingFrequency;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JTextField;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Fills the new-contract form from an expired or cancelled contract ("Renovar"). The renewal starts the day after the
 * old contract's end, or today when that is already past; the number is left for the user, as it must be new.
 */
final class RecurringContractRenewal {

    private RecurringContractRenewal() {}

    static void fill(RecurringContractDTO from, DateTimeFormatter dateFormat, JTextField customerId, JTextField description,
                     JComboBox<BillingFrequency> frequency, JComboBox<Integer> day, JTextField amount, JTextField startDate,
                     JCheckBox autoRenew) {
        customerId.setText(from.customerId() == null ? "" : String.valueOf(from.customerId()));
        description.setText(from.description() == null ? "" : from.description());
        if (from.frequency() != null) frequency.setSelectedItem(from.frequency());
        day.setSelectedItem(from.billingDayOfMonth());
        amount.setText(from.fixedAmount() == null ? "" : from.fixedAmount().toPlainString());
        LocalDate start = from.endDate() == null ? LocalDate.now() : from.endDate().plusDays(1);
        startDate.setText((start.isBefore(LocalDate.now()) ? LocalDate.now() : start).format(dateFormat));
        autoRenew.setSelected(from.autoRenew());
    }
}
