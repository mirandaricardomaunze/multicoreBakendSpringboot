/** Espelha desktop/client/LicenseApiClient.java */
import { http } from '@/api/http';
import type { AcceptLicenseRequest, LicenseAcceptanceDTO, LicenseTermsDTO } from '@/contracts/generated';

export const REPRESENTATION_DECLARATION = 'Li o contrato e declaro possuir poderes para o aceitar em nome da empresa.';

export const licenseApi = {
  currentTerms: () => http.get<LicenseTermsDTO>('/api/license/current'),
  accept: (terms: LicenseTermsDTO) =>
    http.post<LicenseAcceptanceDTO>('/api/license/accept', {
      version: terms.version, sha256: terms.sha256, authorizedRepresentative: true, declaration: REPRESENTATION_DECLARATION,
    } satisfies AcceptLicenseRequest),
};
