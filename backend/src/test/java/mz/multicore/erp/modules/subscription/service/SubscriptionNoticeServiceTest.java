package mz.multicore.erp.modules.subscription.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.subscription.dto.SubscriptionNoticeDTO;
import mz.multicore.erp.modules.subscription.model.PlanType;
import mz.multicore.erp.modules.subscription.model.Subscription;
import mz.multicore.erp.modules.subscription.repository.SubscriptionPaymentRepository;
import mz.multicore.erp.modules.subscription.repository.SubscriptionRepository;
import mz.multicore.erp.modules.users.model.AppUser;
import mz.multicore.erp.modules.users.service.AppUserLookup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Plan notice by email: who receives it, and the plan never depends on the sending. */
class SubscriptionNoticeServiceTest {

    private SubscriptionRepository subscriptionRepository;
    private CompanyRepository companyRepository;
    private AppUserLookup userLookup;
    private JavaMailSender mailSender;
    private ObjectProvider<JavaMailSender> provider;
    private SubscriptionNoticeService service;
    private Company company;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        subscriptionRepository = mock(SubscriptionRepository.class);
        companyRepository = mock(CompanyRepository.class);
        userLookup = mock(AppUserLookup.class);
        mailSender = mock(JavaMailSender.class);
        provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mailSender);
        SubscriptionQueryService queryService = new SubscriptionQueryService(subscriptionRepository,
                mock(SubscriptionPaymentRepository.class), new CompanyLookup(companyRepository));
        service = new SubscriptionNoticeService(subscriptionRepository, queryService, userLookup, provider,
                mock(AuditLogService.class));

        company = new Company();
        company.setId(7L);
        company.setName("Loja Central");
        when(companyRepository.findById(7L)).thenReturn(Optional.of(company));
        Subscription sub = new Subscription();
        sub.setCompanyId(7L);
        sub.setPlan(PlanType.PRO);
        sub.setMonthlyPrice(new BigDecimal("1500"));
        sub.setValidUntil(LocalDate.of(2027, 1, 31));
        when(subscriptionRepository.findByCompanyId(7L)).thenReturn(Optional.of(sub));
        CurrentUserContext.setCurrentUser("superadmin", "SUPERADMIN");
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    private AppUser admin(String email, boolean active) {
        AppUser user = mock(AppUser.class);
        when(user.isActive()).thenReturn(active);
        when(user.getRoleForCompany(7L)).thenReturn("ADMIN");
        when(user.getEmail()).thenReturn(email);
        return user;
    }

    @Test
    @DisplayName("Email da empresa recebe o plano, o preço e a validade")
    void sendsToCompanyEmail() {
        company.setEmail("geral@lojacentral.co.mz");

        SubscriptionNoticeDTO result = service.sendPlanNotice(7L);

        assertThat(result.sent()).isTrue();
        assertThat(result.recipient()).isEqualTo("geral@lojacentral.co.mz");
        assertThat(result.message()).isEqualTo("Aviso do plano enviado para geral@lojacentral.co.mz.");
        ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        assertThat(mail.getValue().getTo()).containsExactly("geral@lojacentral.co.mz");
        assertThat(mail.getValue().getText()).contains("Profissional", "1500.00 MT", "31/01/2027", "Loja Central");
    }

    @Test
    @DisplayName("Sem email na empresa, vai para o primeiro administrador activo com email")
    void fallsBackToActiveAdmin() {
        company.setEmail(" ");
        AppUser inactive = admin("antigo@x.co.mz", false);
        AppUser noEmail = admin(null, true);
        AppUser good = admin("dono@x.co.mz", true);
        when(userLookup.listForCompany(7L)).thenReturn(List.of(inactive, noEmail, good));

        SubscriptionNoticeDTO result = service.sendPlanNotice(7L);

        assertThat(result.sent()).isTrue();
        assertThat(result.recipient()).isEqualTo("dono@x.co.mz");
    }

    @Test
    @DisplayName("Sem nenhum email, não envia e diz qual empresa")
    void noRecipient() {
        when(userLookup.listForCompany(7L)).thenReturn(List.of());

        SubscriptionNoticeDTO result = service.sendPlanNotice(7L);

        assertThat(result.sent()).isFalse();
        assertThat(result.message()).contains("Loja Central", "não foi enviado");
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    @DisplayName("Falha do SMTP devolve aviso, não excepção: o plano já ficou gravado")
    void smtpFailureIsReported() {
        company.setEmail("geral@lojacentral.co.mz");
        doThrow(new MailSendException("timeout")).when(mailSender).send(any(SimpleMailMessage.class));

        SubscriptionNoticeDTO result = service.sendPlanNotice(7L);

        assertThat(result.sent()).isFalse();
        assertThat(result.message()).contains("geral@lojacentral.co.mz", "O plano ficou gravado");
    }

    @Test
    @DisplayName("Servidor sem SMTP configurado diz isso mesmo")
    void noMailServer() {
        company.setEmail("geral@lojacentral.co.mz");
        when(provider.getIfAvailable()).thenReturn(null);

        assertThat(service.sendPlanNotice(7L).message()).contains("não está configurado");
    }

    @Test
    @DisplayName("Só o superadmin envia")
    void requiresSuperAdmin() {
        CurrentUserContext.setCurrentUser("gerente", "ADMIN");

        assertThatThrownBy(() -> service.sendPlanNotice(7L)).isInstanceOf(RuntimeException.class);
    }

    @Test
    @DisplayName("Empresa sem assinatura não tem plano para avisar")
    void noSubscription() {
        when(subscriptionRepository.findByCompanyId(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.sendPlanNotice(7L)).isInstanceOf(BusinessRuleException.class);
    }
}
