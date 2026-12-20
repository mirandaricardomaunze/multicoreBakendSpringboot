/** CRM & Assistência — equivalente web do CRMPanel do desktop (Pedidos de Assistência · Folhas de Obra). */
import { HiOutlineChatBubbleLeftRight, HiOutlineLifebuoy, HiOutlineWrenchScrewdriver } from 'react-icons/hi2';
import { ErrorState, PageHeader, Tabs, useTab } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { crmApi } from '@/api/modules/crm';
import { TicketsTab } from './TicketsTab';
import { WorkSheetsTab } from './WorkSheetsTab';

export default function CrmPage() {
  const [tab, setTab] = useTab('pedidos');
  const tickets = useApi(['crm', 'tickets'], crmApi.getAllTickets);
  const worksheets = useApi(['crm', 'worksheets'], crmApi.getAllWorkSheets);
  const refresh = () => { tickets.refetch(); worksheets.refetch(); };
  const error = tickets.error ?? worksheets.error;

  return (
    <>
      <PageHeader title="CRM & Assistência" subtitle="Pedidos dos clientes e folhas de obra da assistência técnica" icon={<HiOutlineChatBubbleLeftRight />} />
      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'pedidos', label: 'Pedidos de Assistência', icon: <HiOutlineLifebuoy /> },
        { id: 'folhas', label: 'Folhas de Obra', icon: <HiOutlineWrenchScrewdriver /> },
      ]} />
      {error ? <ErrorState error={error} onRetry={refresh} /> : tab === 'folhas' ? (
        <WorkSheetsTab worksheets={worksheets.data ?? []} tickets={tickets.data ?? []} loading={worksheets.isLoading} onRefresh={refresh} />
      ) : (
        <TicketsTab tickets={tickets.data ?? []} loading={tickets.isLoading} onRefresh={refresh} />
      )}
    </>
  );
}
