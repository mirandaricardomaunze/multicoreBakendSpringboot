package mz.multicore.erp.gui.components;

import mz.multicore.erp.modules.financeira.dto.TreasuryAccountDTO;
import mz.multicore.erp.modules.financeira.model.TreasuryAccountType;
import org.junit.jupiter.api.Test;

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
