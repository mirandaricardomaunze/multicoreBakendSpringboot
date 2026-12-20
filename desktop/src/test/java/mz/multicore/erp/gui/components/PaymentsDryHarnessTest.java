package mz.multicore.erp.gui.components;

import mz.multicore.erp.modules.financeira.dto.TreasuryAccountDTO;
import mz.multicore.erp.modules.financeira.model.TreasuryAccountType;
import org.junit.jupiter.api.Test;

import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Harness of docs/PAGAMENTOS_DIALOGO_SPEC.md: one list of payment methods and one payment form. */
class PaymentsDryHarnessTest {

    private static final Path GUI = Path.of("src/main/java/mz/multicore/erp/gui");

    /** The POS (own design, store credit) and the platform billing (other server codes) keep their own lists. */
    private static boolean outsideTheRule(Path file) {
        String name = file.getFileName().toString();
        return name.equals("PaymentMethods.java") || name.startsWith("Pos")
                || file.toString().contains("platform") || name.equals("SubscriptionRenewalDialog.java");
    }

    @Test
    void pg01_oneWordPerMethodEverywhere() {
        assertThat(UIHelper.humanStatus("CASH")).isEqualTo("Numerário");
        assertThat(UIHelper.humanStatus("DINHEIRO")).isEqualTo("Numerário");
        assertThat(UIHelper.humanStatus("BANK_TRANSFER")).isEqualTo("Transferência");
        assertThat(PaymentMethods.labelOf("M-PESA")).isEqualTo("M-Pesa");
        assertThat(PaymentMethods.labelOf("APROVADO")).isNull();
    }

    @Test
    void pg01_noHandWrittenPaymentCodesOutsideTheCatalogue() throws IOException {
        List<String> offenders;
        try (Stream<Path> files = Files.walk(GUI)) {
            offenders = files.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> !outsideTheRule(p))
                    .filter(p -> {
                        try {
                            String source = Files.readString(p);
                            return source.contains("\"CASH\"") || source.contains("\"BANK_TRANSFER\"");
                        } catch (IOException e) {
                            throw new IllegalStateException(e);
                        }
                    })
                    .map(p -> GUI.relativize(p).toString())
                    .toList();
        }
        assertThat(offenders).as("métodos de pagamento vêm de PaymentMethods").isEmpty();
    }

    @Test
    void pg02_paymentDialogsShareTheForm() throws IOException {
        for (String file : List.of("commercial/OutstandingPaymentDialog.java", "commercial/ReceiptPaymentDialog.java")) {
            String source = Files.readString(GUI.resolve(file));
            assertThat(source).as(file).contains("PaymentForm.create(").contains("PaymentForm.summary(")
                    .doesNotContain("new JComboBox").doesNotContain("%,.2f");
        }
    }

    @Test
    void pg04_receiptsOfferBothMobileWallets() throws IOException {
        // A customer paying an invoice by e-Mola had no matching method on the receipt, only M-Pesa.
        for (String file : List.of("commercial/ReceiptPaymentDialog.java", "commercial/ReceiptsPanel.java")) {
            assertThat(Files.readString(GUI.resolve(file))).as(file)
                    .contains("PaymentMethods.Method.MPESA").contains("PaymentMethods.Method.EMOLA");
        }
    }

    @Test
    void pg05_creditSaleCanBePaidByMobileWalletWithReference() throws IOException {
        // A customer paying a credit sale (fiado) later could only use cash, card or transfer.
        assertThat(Files.readString(GUI.resolve("commercial/OutstandingPaymentDialog.java")))
                .contains("Method.MPESA").contains("Method.EMOLA");

        List<TreasuryAccountDTO> accounts = List.of(
                new TreasuryAccountDTO(1L, "Banco", "001", TreasuryAccountType.BANK, BigDecimal.TEN),
                new TreasuryAccountDTO(2L, "Caixa", "002", TreasuryAccountType.CASH, BigDecimal.ONE));
        PaymentForm form = PaymentForm.create(accounts, new BigDecimal("300"), true,
                PaymentMethods.Method.CASH, PaymentMethods.Method.MPESA, PaymentMethods.Method.EMOLA);
        JPanel panel = form.panel(null);
        @SuppressWarnings("unchecked")
        JComboBox<PaymentMethods.Method> method = (JComboBox<PaymentMethods.Method>) find(panel, JComboBox.class, 0);
        JTextField reference = find(panel, JTextField.class, 1);

        assertThat(form.referenceOrNull()).as("numerário sem referência").isNull();
        for (PaymentMethods.Method wallet : List.of(PaymentMethods.Method.MPESA, PaymentMethods.Method.EMOLA)) {
            method.setSelectedItem(wallet);
            reference.setText("  ");
            assertThatThrownBy(form::referenceOrNull).as(wallet.name()).isInstanceOf(FieldValidationException.class)
                    .hasMessageContaining("referência");
            assertThat(form.accountId()).as("carteira móvel vai para a conta bancária").isEqualTo(1L);
            reference.setText(" QWE123ABC ");
            assertThat(form.referenceOrNull()).isEqualTo("QWE123ABC");
        }
    }

    /** The {@code index}-th component of {@code type} in the panel, depth first. */
    private static <T> T find(java.awt.Container root, Class<T> type, int index) {
        List<T> found = new java.util.ArrayList<>();
        collect(root, type, found);
        return found.get(index);
    }

    private static <T> void collect(java.awt.Container root, Class<T> type, List<T> found) {
        for (java.awt.Component child : root.getComponents()) {
            if (type.isInstance(child)) found.add(type.cast(child));
            if (child instanceof java.awt.Container container) collect(container, type, found);
        }
    }

    @Test
    void pg03_accountFollowsTheMethodAndAmountIsCheckedOnTheField() {
        List<TreasuryAccountDTO> accounts = List.of(
                new TreasuryAccountDTO(1L, "Banco", "001", TreasuryAccountType.BANK, BigDecimal.TEN),
                new TreasuryAccountDTO(2L, "Caixa", "002", TreasuryAccountType.CASH, BigDecimal.ONE));
        PaymentForm cash = PaymentForm.create(accounts, new BigDecimal("550"), true,
                PaymentMethods.Method.CASH, PaymentMethods.Method.CARD);
        assertThat(cash.methodCode()).isEqualTo("CASH");
        assertThat(cash.accountId()).isEqualTo(2L);
        assertThat(cash.amount()).isEqualByComparingTo("550");
        assertThat(cash.referenceOrNull()).isNull();

        PaymentForm card = PaymentForm.create(accounts, BigDecimal.ZERO, false, PaymentMethods.Method.CARD);
        assertThat(card.accountId()).isEqualTo(1L);
        assertThatThrownBy(card::amount).isInstanceOf(FieldValidationException.class);
    }
}
