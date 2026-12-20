import type { FuelType, MaintenanceType, VehicleDTO, VehicleStatus } from '@/contracts/generated';
import type { Tone } from '@/components/ui';
import { fmtInt } from '@/lib/format';

export const FUEL_LABELS: Record<FuelType, string> = {
  DIESEL: 'Gasóleo (Diesel)', PETROL: 'Gasolina', HYBRID: 'Híbrido', ELECTRIC: 'Eléctrico',
};
export const VEHICLE_STATUS: Record<VehicleStatus, { label: string; tone: Tone }> = {
  OPERATIONAL: { label: 'Operacional', tone: 'green' },
  MAINTENANCE: { label: 'Manutenção', tone: 'amber' },
  INSPECTION: { label: 'Inspecção', tone: 'blue' },
  OUT_OF_SERVICE: { label: 'Fora de serviço', tone: 'red' },
  SOLD: { label: 'Vendido', tone: 'slate' },
};
export const MAINTENANCE_LABELS: Record<MaintenanceType, string> = {
  SERVICE: 'Revisão', REPAIR: 'Reparação', TYRES: 'Pneus', OTHER: 'Outro',
};
export const MANIFEST_STATUS: Record<string, { label: string; tone: Tone }> = {
  IN_TRANSIT: { label: 'Em trânsito', tone: 'amber' },
  COMPLETED: { label: 'Concluído', tone: 'green' },
  CANCELLED: { label: 'Cancelado', tone: 'red' },
};

export const km = (v: number | null | undefined) => (v == null ? '—' : `${fmtInt(v)} Km`);
export const kmPerL = (v: number | null | undefined) => (v != null && v > 0 ? `${v.toFixed(1).replace('.', ',')} Km/L` : '—');
export const vehicleLabel = (v: VehicleDTO) => `${v.licensePlate ?? ''} — ${v.make ?? ''} ${v.model ?? ''}`.trim();
/** "1.234,5" / "1234.5" → número (NaN se inválido). */
export const parseNum = (s: string) => {
  const t = s.trim();
  if (!t) return NaN;
  return Number(t.includes(',') ? t.replace(/\./g, '').replace(',', '.') : t);
};
