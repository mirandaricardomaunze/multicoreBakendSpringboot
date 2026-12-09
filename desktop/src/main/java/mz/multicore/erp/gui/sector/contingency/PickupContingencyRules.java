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
 * Regras do talão provisório de levantamento emitido sem ligação ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md}
 * §3.2), sem I/O: quando se pode emitir, quanto se pode entregar por linha e a chave única que o identifica ao
 * sincronizar. O servidor volta a validar tudo quando a ligação regressa.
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

    /** Só uma falha de rede/timeout autoriza o provisório; uma recusa do servidor mostra-se como sempre. */
    public static boolean mayIssueOffline(Throwable failure) {
        return ConnectivityErrors.isConnectivityError(failure);
    }

    /** Chave {@code CONT-LV-YYYYMMDD-HHMMSS-XXXX}, que segue como {@code requestKey} ao sincronizar. */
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
     * O que ainda se pode entregar sem ligação, por linha da fatura: saldo guardado menos o que já saiu em talões
     * provisórios por sincronizar. Nunca negativo.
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
     * Valida um talão provisório contra o saldo guardado. Recusa conta fechada ou anulada, fatura anulada, prazo
     * vencido sem sessão de gestão, linhas repetidas ou de outra fatura e quantidades acima do disponível.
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
