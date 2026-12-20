package mz.multicore.erp.modules.subscription.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.architecture.validation.ValidationPatterns;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.subscription.dto.SubscriptionNoticeDTO;
import mz.multicore.erp.modules.subscription.model.Subscription;
import mz.multicore.erp.modules.subscription.repository.SubscriptionRepository;
import mz.multicore.erp.modules.users.model.AppUser;
import mz.multicore.erp.modules.users.model.UserRole;
import mz.multicore.erp.modules.users.service.AppUserLookup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Notifies the client company, by email, of the plan the superadmin has just set.
 *
 * <p>Recipient: the email on the company's record; if empty or invalid, that of the first active
 * administrator of the company with an email. With none, it does not send and says why. A sending failure
 * never undoes the plan: the plan is saved beforehand, in another request.
 */
@Service
public class SubscriptionNoticeService {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionNoticeService.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionQueryService queryService;
    private final AppUserLookup userLookup;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final AuditLogService auditLogService;

    public SubscriptionNoticeService(SubscriptionRepository subscriptionRepository,
                                     SubscriptionQueryService queryService,
                                     AppUserLookup userLookup,
                                     ObjectProvider<JavaMailSender> mailSenderProvider,
                                     AuditLogService auditLogService) {
        this.subscriptionRepository = subscriptionRepository;
        this.queryService = queryService;
        this.userLookup = userLookup;
        this.mailSenderProvider = mailSenderProvider;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public SubscriptionNoticeDTO sendPlanNotice(Long companyId) {
        PermissionGuard.requireSuperAdmin("enviar o aviso do plano");
        Company company = queryService.requireCompany(companyId);
        Subscription sub = subscriptionRepository.findByCompanyId(companyId)
                .orElseThrow(() -> new BusinessRuleException("A empresa não tem assinatura definida."));

        Optional<String> recipient = resolveRecipient(company);
        if (recipient.isEmpty()) {
            return outcome(company, false, null, "A empresa " + company.getName()
                    + " não tem email no registo nem no administrador. O aviso do plano não foi enviado.");
        }
        String to = recipient.get();

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            return outcome(company, false, to,
                    "O envio de emails não está configurado no servidor. O aviso do plano não foi enviado.");
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(to);
            message.setSubject("Multicore ERP: plano da empresa " + company.getName());
            message.setText(body(company, sub));
            mailSender.send(message);
            return outcome(company, true, to, "Aviso do plano enviado para " + to + ".");
        } catch (Exception ex) {
            log.warn("Aviso do plano de {} para {} falhou: {}", company.getName(), to, ex.getMessage());
            return outcome(company, false, to, "Não foi possível enviar o aviso do plano para " + to
                    + ". O plano ficou gravado; tente enviar de novo mais tarde.");
        }
    }

    Optional<String> resolveRecipient(Company company) {
        if (ValidationPatterns.isValidEmail(company.getEmail())) {
            return Optional.of(company.getEmail().trim());
        }
        return userLookup.listForCompany(company.getId()).stream()
                .filter(AppUser::isActive)
                .filter(user -> UserRole.ADMIN.name().equals(user.getRoleForCompany(company.getId())))
                .map(AppUser::getEmail)
                .filter(ValidationPatterns::isValidEmail)
                .map(String::trim)
                .findFirst();
    }

    private String body(Company company, Subscription sub) {
        String validUntil = sub.getValidUntil() == null ? "sem data de fim" : DATE.format(sub.getValidUntil());
        BigDecimal price = sub.getMonthlyPrice() == null ? BigDecimal.ZERO : sub.getMonthlyPrice();
        return "Olá,\n\n"
                + "O plano da empresa " + company.getName() + " no Multicore ERP foi definido:\n\n"
                + "  Plano: " + sub.getPlan().label() + "\n"
                + "  Preço mensal: " + price.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString() + " MT\n"
                + "  Válido até: " + validUntil + "\n\n"
                + "Para renovar ou tirar dúvidas, responda a este email.\n\n"
                + "Multicore ERP\n";
    }

    private SubscriptionNoticeDTO outcome(Company company, boolean sent, String recipient, String message) {
        auditLogService.logEvent(CurrentUserContext.getUsername(), company.getId(),
                sent ? "SUBSCRIPTION_NOTICE_SENT" : "SUBSCRIPTION_NOTICE_FAILED", message);
        return new SubscriptionNoticeDTO(sent, recipient, message);
    }
}
