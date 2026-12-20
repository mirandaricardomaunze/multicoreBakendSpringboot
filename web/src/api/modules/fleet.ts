/** Espelha desktop/client/FleetApiClient.java */
import { http } from '@/api/http';
import type {
  CreateFleetManifestRequest, CreateVehicleRequest, DeliveryGuideDTO, FleetManifestDTO, FuelLogDTO, RecordFuelLogRequest,
  RecordMaintenanceRequest, UpdateServicePlanRequest, VehicleDTO, VehicleMaintenanceDTO, VehicleServiceStatusDTO, VehicleStatus,
} from '@/contracts/generated';

export const fleetApi = {
  listVehicles: () => http.get<VehicleDTO[]>('/api/fleet/vehicles'),
  getVehicle: (id: number) => http.get<VehicleDTO>(`/api/fleet/vehicles/${id}`),
  createVehicle: (req: CreateVehicleRequest) => http.post<VehicleDTO>('/api/fleet/vehicles', req),
  recordFuel: (req: RecordFuelLogRequest) => http.post<FuelLogDTO>('/api/fleet/fuel', req),
  listFuelLogs: (vehicleId: number) => http.get<FuelLogDTO[]>(`/api/fleet/vehicles/${vehicleId}/fuel`),
  updateStatus: (vehicleId: number, status: VehicleStatus) =>
    http.patch<VehicleDTO>(`/api/fleet/vehicles/${vehicleId}/status`, undefined, { query: { status } }),
  createManifest: (req: CreateFleetManifestRequest) => http.post<FleetManifestDTO>('/api/fleet/manifests', req),
  listManifests: () => http.get<FleetManifestDTO[]>('/api/fleet/manifests'),
  getManifest: (id: number) => http.get<FleetManifestDTO>(`/api/fleet/manifests/${id}`),
  updateManifestStatus: (id: number, status: string) =>
    http.patch<FleetManifestDTO>(`/api/fleet/manifests/${id}/status`, undefined, { query: { status } }),
  printManifest: (id: number) => http.getBlob(`/api/fleet/manifests/${id}/pdf`),
  listDeliveryGuides: () => http.get<DeliveryGuideDTO[]>('/api/comercial/delivery-guides'),
  recordMaintenance: (req: RecordMaintenanceRequest) => http.post<VehicleMaintenanceDTO>('/api/fleet/maintenance', req),
  listMaintenance: () => http.get<VehicleMaintenanceDTO[]>('/api/fleet/maintenance'),
  serviceStatus: () => http.get<VehicleServiceStatusDTO[]>('/api/fleet/maintenance/service-status'),
  setServicePlan: (vehicleId: number, req: UpdateServicePlanRequest) =>
    http.put<VehicleServiceStatusDTO>(`/api/fleet/vehicles/${vehicleId}/service-plan`, req),
};
