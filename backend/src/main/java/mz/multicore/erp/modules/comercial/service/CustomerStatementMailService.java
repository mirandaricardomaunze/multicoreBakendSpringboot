package mz.multicore.erp.modules.comercial.service;

import jakarta.mail.internet.MimeMessage;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.dto.EmailDispatchResultDTO;
import mz.multicore.erp.modules.comercial.dto.SendStatementEmailRequest;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.repository.ClientRepository;
import mz.multicore.erp.modules.printing.CustomerStatementPrintService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Serviço de envio direto de extratos de conta corrente por correio eletrónico (email).
 * Incorpora renderização oficial em PDF, composição de mensagem e suporte resiliente a SMTP.
 */
@Service
public class CustomerStatementMailService {

    private static final Logger log = LoggerFactory.getLogger(CustomerStatementMailService.class);
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final CustomerStatementPrintService printService;
    private final ClientRepository clientRepository;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final boolean simulationEnabled;

    @Autowired
    public CustomerStatementMailService(
            CustomerStatementPrintService printService,
            ClientRepository clientRepository,
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${comercial.statement-email.simulation-enabled:false}") boolean simulationEnabled,
            Environment environment
    ) {
        this.printService = printService;
        this.clientRepository = clientRepository;
        this.mailSenderProvider = mailSenderProvider;
        this.simulationEnabled = simulationEnabled && !environment.acceptsProfiles(Profiles.of("prod"));
    }

    public CustomerStatementMailService(
            CustomerStatementPrintService printService,
            ClientRepository clientRepository,
            ObjectProvider<JavaMailSender> mailSenderProvider,
            boolean simulationEnabled
    ) {
        this.printService = printService;
        this.clientRepository = clientRepository;
        this.mailSenderProvider = mailSenderProvider;
        this.simulationEnabled = simulationEnabled;
    }

    public CustomerStatementMailService(
            CustomerStatementPrintService printService,
            ClientRepository clientRepository,
            ObjectProvider<JavaMailSender> mailSenderProvider
    ) {
        this(printService, clientRepository, mailSenderProvider, false);
    }

    public EmailDispatchResultDTO sendStatementEmail(SendStatementEmailRequest request) {
        if (request == null || request.clientId() == null) {
            throw new BusinessRuleException("Cliente é obrigatório para envio de extrato por correio electrónico.");
        }

        String email = request.recipientEmail() != null ? request.recipientEmail().trim() : "";
        if (email.isBlank() || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new BusinessRuleException("O endereço de correio electrónico informado é inválido: " + email);
        }

        Long companyId = CurrentUserContext.getCurrentCompanyId();
        Client client = clientRepository.findByIdAndCompaniesId(request.clientId(), companyId)
                .orElseThrow(() -> new BusinessRuleException("Cliente não encontrado para a empresa activa."));

        // Renderizar o documento oficial em PDF
        byte[] pdfBytes = printService.render(companyId, request.clientId(), request.startDate(), request.endDate());
        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new BusinessRuleException("Falha ao gerar o extrato em PDF para anexação ao email.");
        }

        String clientName = client.getName() != null ? client.getName() : "Estimado Cliente";
        String subject = request.subject() != null && !request.subject().isBlank()
                ? request.subject().trim()
                : "Extrato de Conta Corrente - " + clientName;

        String note = request.messageNote() != null && !request.messageNote().isBlank()
                ? request.messageNote().trim()
                : "Em anexo enviamos o extrato actualizado da sua conta corrente para conferência e reconciliação.";

        String body = "Exmo.(a) " + clientName + ",\n\n"
                + note + "\n\n"
                + "Qualquer questão ou esclarecimento relativo aos movimentos, não hesite em contactar o nosso departamento financeiro.\n\n"
                + "Com os melhores cumprimentos,\n"
                + "MULTICORE ERP";

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        String messageId = UUID.randomUUID().toString();

        if (mailSender != null) {
            try {
                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
                helper.setTo(email);
                helper.setSubject(subject);
                helper.setText(body, false);
                helper.addAttachment("extrato_conta_corrente.pdf", new ByteArrayResource(pdfBytes), "application/pdf");

                mailSender.send(message);
                log.info("Extrato enviado com sucesso por correio electrónico para {} (ID: {})", email, messageId);

                return new EmailDispatchResultDTO(
                        true,
                        "Extrato de conta corrente enviado com sucesso para " + email,
                        email,
                        messageId
                );
            } catch (Exception ex) {
                log.warn("Erro no envio SMTP directo para {}: {}", email, ex.getMessage());
                throw new BusinessRuleException("Não foi possível enviar o extrato por correio electrónico. Tente novamente.");
            }
        } else {
            if (!simulationEnabled) {
                log.warn("Envio de extrato recusado: servidor SMTP não configurado.");
                throw new BusinessRuleException("O envio por correio electrónico não está configurado.");
            }
            log.info("Modo de simulação SMTP activo: Extrato de {} para {} gerado com sucesso (tamanho: {} bytes)",
                    clientName, email, pdfBytes.length);
            return new EmailDispatchResultDTO(
                    true,
                    "Extrato de conta corrente gerado e processado com sucesso para " + email,
                    email,
                    "SIM-" + messageId.substring(0, 8)
            );
        }
    }
}
