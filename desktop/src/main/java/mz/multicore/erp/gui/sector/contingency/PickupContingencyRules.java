package mz.multicore.erp.gui.sector.contingency;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.desktop.client.ConnectivityErrors;
import mz.multicore.erp.modules.pickup.dto.IssuePickupLineRequest;
import mz.multicore.erp.modules.pickup.model.PickupAccountStatus;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * Rules of the provisional pickup slip issued without a connection ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md}
 * §3.2), without I/O: when it can be issued, how much can be delivered per line and the unique key that identifies it on
 * synchronization. The server validates everything again when the connection returns.
 */
public final class PickupContingencyRules {

    public static final String KEY_PREFIX = "CONT-LV-";
    private static final DateTimeFormatter KEY_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String KEY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int KEY_SUFFIX_LENGTH = 4;
    private static final RandomGenerator SECURE_RANDOM = new SecureRandom();

    private PickupContingencyRules() {
    }

    /** Only a network failure/timeout allows the provisional slip; a server refusal is shown as usual. */
    public static boolean mayIssueOffline(Throwable failure) {
        return ConnectivityErrors.isConnectivityError(failure);
    }

    /** Key {@code CONT-LV-YYYYMMDD-HHMMSS-XXXX}, sent as {@code requestKey} on synchronization. */
    public static String newKey(LocalDateTime issuedAt) {
        return newKey(issuedAt, SECURE_RANDOM);
    }

    static String newKey(LocalDateTime issuedAt, RandomGenerator random) {
        StringBuilder suffix = new StringBuilder(KEY_SUFFIX_LENGTH);
        for (int i = 0; i < KEY_SUFFIX_LENGTH; i++) {
            suffix.append(KEY_ALPHABET.charAt(random.nextInt(KEY_ALPHABET.length())));
        }
        return KEY_PREFIX + issuedAt.format(KEY_TIME) + "-" + suffix;
    }

    /**
     * What can still be delivered without a connection, per invoice line: stored balance minus what already left on
     * provisional slips pending synchronization. Never negative.
     */
    public static Map<Long, BigDecimal> available(PickupOfflineAccount account, Map<Long, BigDecimal> pendingByLine) {
        Map<Long, BigDecimal> available = new LinkedHashMap<>();
        for (PickupOfflineLine line : account.lines()) {
            BigDecimal left = nz(line.balance()).subtract(nz(pendingByLine.get(line.invoiceLineId())));
            available.put(line.invoiceLineId(), left.signum() < 0 ? BigDecimal.ZERO : left);
        }
        return available;
    }

    /**
     * Validates a provisional slip against the stored balance. Refuses a closed or cancelled account, a cancelled invoice, an expired
     * deadline without a management session, repeated lines or lines from another invoice, and quantities above what is available.
     */
    public static void validate(PickupOfflineAccount account, List<IssuePickupLineRequest> lines,
                                Map<Long, BigDecimal> pendingByLine, boolean managerSession, LocalDate today) {
        if (account == null) {
            throw new BusinessRuleException("Esta conta não tem saldo guardado neste computador: sem ligação não é possível entregar.");
        }
        String invoice = account.invoiceNumber();
        if (PickupAccountStatus.CANCELLED.name().equals(account.status()) || !account.invoiceActive()) {
            throw new BusinessRuleException("A fatura " + invoice + " foi anulada: não há material a entregar.");
        }
        if (!PickupAccountStatus.OPEN.name().equals(account.status())) {
            throw new BusinessRuleException("Todo o material da fatura " + invoice + " já foi levantado.");
        }
        if (account.deadline() != null && account.deadline().isBefore(today) && !managerSession) {
            throw new BusinessRuleException("O prazo de levantamento da fatura " + invoice + " venceu a "
                    + DATE.format(account.deadline()) + ": só a gestão pode entregar este material.");
        }
        validateLines(account, lines, available(account, pendingByLine));
    }

    private static void validateLines(PickupOfflineAccount account, List<IssuePickupLineRequest> lines,
                                      Map<Long, BigDecimal> available) {
        if (lines == null || lines.isEmpty()) {
            throw new BusinessRuleException("Indique pelo menos uma linha a levantar.");
        }
        Set<Long> seen = new HashSet<>();
        boolean any = false;
        for (IssuePickupLineRequest request : lines) {
            if (request.invoiceLineId() == null || !available.containsKey(request.invoiceLineId())) {
                throw new BusinessRuleException("A linha indicada não pertence a esta fatura.");
            }
            if (!seen.add(request.invoiceLineId())) {
                throw new BusinessRuleException("A mesma linha aparece duas vezes no levantamento.");
            }
            BigDecimal quantity = nz(request.quantity());
            if (quantity.signum() < 0) {
                throw new BusinessRuleException("A quantidade a levantar não pode ser negativa.");
            }
            if (quantity.signum() == 0) continue;
            any = true;
            BigDecimal limit = available.get(request.invoiceLineId());
            if (quantity.compareTo(limit) > 0) {
                throw new BusinessRuleException("Sem ligação só pode entregar " + DisplayNumbers.qty(limit) + " de "
                        + productName(account, request.invoiceLineId())
                        + " (último saldo guardado, já descontados os talões provisórios por sincronizar); pediu "
                        + DisplayNumbers.qty(quantity) + ".");
            }
        }
        if (!any) throw new BusinessRuleException("Indique uma quantidade maior que zero em pelo menos uma linha.");
    }

    private static String productName(PickupOfflineAccount account, Long invoiceLineId) {
        return account.lines().stream().filter(l -> invoiceLineId.equals(l.invoiceLineId()))
                .map(PickupOfflineLine::productName).findFirst().orElse("artigo");
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
