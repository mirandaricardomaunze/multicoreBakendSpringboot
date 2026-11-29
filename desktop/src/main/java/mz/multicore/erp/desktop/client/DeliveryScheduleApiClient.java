package mz.multicore.erp.desktop.client;

import mz.multicore.erp.modules.comercial.dto.ConfirmDeliveryRequest;
import mz.multicore.erp.modules.comercial.dto.DeliveryAgendaDTO;
import mz.multicore.erp.modules.comercial.dto.DeliveryProofDTO;
import mz.multicore.erp.modules.comercial.dto.DeliveryScheduleDTO;
import mz.multicore.erp.modules.comercial.dto.MarkNotDeliveredRequest;
import mz.multicore.erp.modules.comercial.dto.RegisterSiteReturnRequest;
import mz.multicore.erp.modules.comercial.dto.ScheduleDeliveryRequest;
import mz.multicore.erp.modules.comercial.dto.SiteReturnDTO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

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

    /** Agenda of one day by truck and period; {@code vehicleId} null = every truck. */
    public DeliveryAgendaDTO agenda(LocalDate day, Long vehicleId) {
        String path = BASE + "agenda?day=" + day + (vehicleId == null ? "" : "&vehicleId=" + vehicleId);
        return clientFactory.authenticatedClient().get(path, DeliveryAgendaDTO.class);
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

    public List<SiteReturnDTO> siteReturns(Long guideId) {
        return clientFactory.authenticatedClient().getList(BASE + guideId + "/site-returns", SiteReturnDTO.class);
    }

    public SiteReturnDTO registerSiteReturn(Long guideId, RegisterSiteReturnRequest request) {
        return clientFactory.authenticatedClient().post(BASE + guideId + "/site-returns", request, SiteReturnDTO.class);
    }

    public SiteReturnDTO receiveSiteReturn(Long returnId) {
        return clientFactory.authenticatedClient().post(BASE + "site-returns/" + returnId + "/receive", null,
                SiteReturnDTO.class);
    }
}
