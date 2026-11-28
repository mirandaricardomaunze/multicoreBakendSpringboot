package mz.multicore.erp.desktop.client;

import mz.multicore.erp.modules.comercial.dto.ConfirmDeliveryRequest;
import mz.multicore.erp.modules.comercial.dto.DeliveryProofDTO;
import mz.multicore.erp.modules.comercial.dto.DeliveryScheduleDTO;
import mz.multicore.erp.modules.comercial.dto.MarkNotDeliveredRequest;
import mz.multicore.erp.modules.comercial.dto.ScheduleDeliveryRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * HTTP client for delivery scheduling, proof of delivery and site returns of the delivery guides
 * (docs/ENTREGAS_AGENDA_PROVA_SPEC.md, endpoints under {@code /api/comercial/delivery-guides}).
 */
@Component
@Profile("desktop")
public class DeliveryScheduleApiClient {

    private static final String BASE = "/api/comercial/delivery-guides/";

    private final DesktopClientFactory clientFactory;

    public DeliveryScheduleApiClient(DesktopClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    public DeliveryScheduleDTO scheduleDelivery(Long guideId, ScheduleDeliveryRequest request) {
        return clientFactory.authenticatedClient().post(BASE + guideId + "/schedule", request, DeliveryScheduleDTO.class);
    }

    public DeliveryScheduleDTO markNotDelivered(Long guideId, String reason) {
        return clientFactory.authenticatedClient().post(BASE + guideId + "/not-delivered",
                new MarkNotDeliveredRequest(reason), DeliveryScheduleDTO.class);
    }

    public DeliveryProofDTO confirmDelivery(Long guideId, ConfirmDeliveryRequest request) {
        return clientFactory.authenticatedClient().post(BASE + guideId + "/deliver", request, DeliveryProofDTO.class);
    }
}
