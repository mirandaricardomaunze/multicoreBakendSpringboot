/**
 * Notice on the sales lists of whoever only sees the documents they created (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §7.7).
 * The server decides and filters the lists; the screen only says so, and never filters by itself.
 */
import { HiOutlineInformationCircle } from 'react-icons/hi2';
import { Banner } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { comercialCoreApi } from '@/api/modules/comercialCore';

export const OWN_DOCUMENTS_NOTICE = 'A mostrar só os documentos criados por si.';

export function OwnDocumentsNotice() {
  const scope = useApi(['comercial', 'document-scope'], () => comercialCoreApi.getDocumentScope(), { staleTime: 60_000 });
  if (!scope.data?.ownOnly) return null;
  return <Banner tone="blue" icon={<HiOutlineInformationCircle />}>{OWN_DOCUMENTS_NOTICE}</Banner>;
}
