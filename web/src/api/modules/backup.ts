/** Espelha desktop/client/BackupApiClient.java (disponível só para super-admin). */
import { http } from '@/api/http';
import type { BackupStatusDTO, BackupVerificationDTO, PhysicalBackupResultDTO } from '@/contracts/generated';

export interface AutoRunResult { time?: string | null; success: boolean; message?: string | null }

export const backupApi = {
  status: () => http.get<BackupStatusDTO>('/api/backup/status'),
  files: () => http.get<string[]>('/api/backup/files'),
  runAuto: () => http.post<AutoRunResult>('/api/backup/auto-run'),
  executeBackup: () => http.post<{ path?: string | null } | null>('/api/backup/logical').then((r) => r?.path ?? null),
  executePhysical: () => http.post<PhysicalBackupResultDTO>('/api/backup/physical'),
  verify: (fileName: string) => http.post<BackupVerificationDTO>('/api/backup/verify', { fileName }),
};
