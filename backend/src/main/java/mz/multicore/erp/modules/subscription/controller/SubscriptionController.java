package mz.multicore.erp.modules.subscription.controller;

import mz.multicore.erp.modules.subscription.dto.RecordPaymentRequest;
import mz.multicore.erp.modules.subscription.dto.SaveSubscriptionRequest;
import mz.multicore.erp.modules.subscription.dto.SubscriptionDTO;
import mz.multicore.erp.modules.subscription.dto.SubscriptionNoticeDTO;
import mz.multicore.erp.modules.subscription.dto.SubscriptionPaymentDTO;
import mz.multicore.erp.modules.subscription.service.SubscriptionNoticeService;
import mz.multicore.erp.modules.subscription.service.SubscriptionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Assinaturas e pagamentos da plataforma. Protegido pelo caminho /api/platform/** (superadmin). */
@RestController
@RequestMapping("/api/platform/subscriptions")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final SubscriptionNoticeService noticeService;

    public SubscriptionController(SubscriptionService subscriptionService, SubscriptionNoticeService noticeService) {
        this.subscriptionService = subscriptionService;
        this.noticeService = noticeService;
    }

    /** Envia à empresa, por email, o plano em vigor. Chamado pelo desktop logo depois de gravar o plano. */
    @PostMapping("/{companyId}/plan-notice")
    public SubscriptionNoticeDTO sendPlanNotice(@PathVariable Long companyId) {
        return noticeService.sendPlanNotice(companyId);
    }

    @GetMapping
    public List<SubscriptionDTO> overview() {
        return subscriptionService.listOverview();
    }

    @PutMapping("/{companyId}")
    public SubscriptionDTO save(@PathVariable Long companyId, @Valid @RequestBody SaveSubscriptionRequest request) {
        return subscriptionService.saveSubscription(companyId, request);
    }

    @PatchMapping("/{companyId}/status")
    public SubscriptionDTO changeStatus(@PathVariable Long companyId, @RequestBody @Valid StatusRequest request) {
        return subscriptionService.changeStatus(companyId, request.status());
    }

    @GetMapping("/{companyId}/payments")
    public List<SubscriptionPaymentDTO> payments(@PathVariable Long companyId) {
        return subscriptionService.listPayments(companyId);
    }

    @PostMapping("/{companyId}/payments")
    public SubscriptionPaymentDTO recordPayment(@PathVariable Long companyId,
                                                @Valid @RequestBody RecordPaymentRequest request) {
        return subscriptionService.recordPayment(companyId, request);
    }

    @GetMapping("/plan-options")
    public List<String> planOptions() {
        return subscriptionService.planOptions();
    }

    @GetMapping("/method-options")
    public List<String> methodOptions() {
        return subscriptionService.methodOptions();
    }

    public record StatusRequest(
            @jakarta.validation.constraints.NotBlank(message = "O estado é obrigatório.")
            @jakarta.validation.constraints.Size(max = 30, message = "O estado não pode exceder 30 caracteres.")
            String status) {}
}
