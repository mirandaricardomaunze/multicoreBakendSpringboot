package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.dto.DeliveryAgendaDTO;
import mz.multicore.erp.modules.comercial.dto.DeliveryAgendaEntryDTO;
import mz.multicore.erp.modules.comercial.dto.DeliveryAgendaVehicleDTO;
import mz.multicore.erp.modules.comercial.model.DeliveryGuide;
import mz.multicore.erp.modules.comercial.model.DeliveryPeriod;
import mz.multicore.erp.modules.comercial.model.Order;
import mz.multicore.erp.modules.comercial.repository.DeliveryGuideRepository;
import mz.multicore.erp.modules.comercial.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lado de leitura da agenda de entregas: as entregas de um dia por camião e período, na empresa activa
 * (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.1). Por omissão mostra o dia de amanhã.
 */
@Service
public class DeliveryAgendaService {

    private static final Comparator<DeliveryGuide> BY_VEHICLE =
            Comparator.comparing(DeliveryGuide::getDeliveryVehicleLabel, Comparator.nullsLast(String::compareTo))
                    .thenComparing(DeliveryGuide::getDeliveryVehicleId)
                    .thenComparing(DeliveryGuide::getGuideNumber, Comparator.nullsLast(String::compareTo));

    private final DeliveryGuideRepository guideRepository;
    private final OrderRepository orderRepository;

    public DeliveryAgendaService(DeliveryGuideRepository guideRepository, OrderRepository orderRepository) {
        this.guideRepository = guideRepository;
        this.orderRepository = orderRepository;
    }

    /** Agenda do dia ({@code null} = amanhã), opcionalmente só de um camião ({@code null} = todos). */
    @Transactional(readOnly = true)
    public DeliveryAgendaDTO agenda(LocalDate day, Long vehicleId) {
        LocalDate effectiveDay = day != null ? day : LocalDate.now().plusDays(1);
        Long companyId = CurrentUserContext.requireCurrentCompanyId();

        List<DeliveryGuide> guides = guideRepository.findScheduledForDay(companyId, effectiveDay).stream()
                .filter(g -> g.getDeliveryVehicleId() != null)
                .filter(g -> vehicleId == null || vehicleId.equals(g.getDeliveryVehicleId()))
                .sorted(BY_VEHICLE)
                .toList();
        Map<Long, Order> orders = ordersOf(guides);

        Map<Long, List<DeliveryGuide>> byVehicle = guides.stream().collect(Collectors.groupingBy(
                DeliveryGuide::getDeliveryVehicleId, LinkedHashMap::new, Collectors.toList()));
        List<DeliveryAgendaVehicleDTO> vehicles = byVehicle.values().stream()
                .map(truckGuides -> new DeliveryAgendaVehicleDTO(
                        truckGuides.get(0).getDeliveryVehicleId(),
                        truckGuides.get(0).getDeliveryVehicleLabel(),
                        entries(truckGuides, DeliveryPeriod.MORNING, orders),
                        entries(truckGuides, DeliveryPeriod.AFTERNOON, orders)))
                .toList();
        return new DeliveryAgendaDTO(effectiveDay, vehicleId, vehicles);
    }

    private Map<Long, Order> ordersOf(List<DeliveryGuide> guides) {
        List<Long> orderIds = guides.stream().map(DeliveryGuide::getOrderId).filter(Objects::nonNull)
                .distinct().toList();
        if (orderIds.isEmpty()) {
            return Map.of();
        }
        return orderRepository.findAllById(orderIds).stream()
                .collect(Collectors.toMap(Order::getId, Function.identity(), (a, b) -> a));
    }

    private static List<DeliveryAgendaEntryDTO> entries(List<DeliveryGuide> guides, DeliveryPeriod period,
                                                        Map<Long, Order> orders) {
        return guides.stream()
                .filter(g -> g.getScheduledPeriod() == period)
                .map(g -> toEntry(g, g.getOrderId() != null ? orders.get(g.getOrderId()) : null))
                .toList();
    }

    /** Morada e contacto: os da encomenda (entrega ao domicílio, Consumidor Final) ou, sem eles, os do cliente. */
    private static DeliveryAgendaEntryDTO toEntry(DeliveryGuide guide, Order order) {
        var client = guide.getClient();
        String address = firstFilled(order != null ? order.getDeliveryAddress() : null,
                client != null ? client.getAddress() : null);
        String contact = firstFilled(order != null ? order.getContactPhone() : null,
                client != null ? client.getEmail() : null);
        return new DeliveryAgendaEntryDTO(
                guide.getId(),
                guide.getGuideNumber(),
                DeliveryGuideQueryService.clientLabel(guide),
                address,
                contact,
                guide.getDeliveryStatus().name(),
                guide.getDeliveryStatus().getLabel(),
                guide.getNotDeliveredReason());
    }

    private static String firstFilled(String preferred, String fallback) {
        String value = DeliveryGuideQueryService.blankToNull(preferred);
        return value != null ? value : DeliveryGuideQueryService.blankToNull(fallback);
    }
}
