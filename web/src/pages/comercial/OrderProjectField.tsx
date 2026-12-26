/**
 * Campo "Obra / projecto" do editor de encomendas, como OrderEditorExtras.java no desktop: obras activas do cliente
 * e ligação da encomenda à obra ao guardar (docs/OBRAS_CLIENTE_SPEC.md).
 */
import { useEffect, useState } from 'react';
import { Select } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { sectorProjectsApi } from '@/api/modules/sectorProjects';
import { useCapabilities } from '@/layout/useMenuModules';
import { moduleEnabled } from '@/layout/modules';

const KEY = ['sector', 'projects'];

/** Obra escolhida no editor: a da encomenda em edição e, depois de guardar, a ligação. */
export function useOrderProject(orderId?: number | null) {
  const enabled = moduleEnabled('obras', useCapabilities());
  const [projectId, setProjectId] = useState('');
  const linked = useApi([...KEY, 'order', orderId], () => sectorProjectsApi.projectOfOrder(orderId!), { enabled: enabled && !!orderId });
  const linkedId = linked.data?.id;
  useEffect(() => { if (linkedId) setProjectId(String(linkedId)); }, [linkedId]);

  /** Liga a encomenda guardada à obra escolhida; devolve o texto a juntar à mensagem de sucesso. */
  const attach = async (savedOrderId?: number | null): Promise<string> => {
    if (!enabled || !projectId || !savedOrderId || String(linkedId ?? '') === projectId) return '';
    try {
      const project = await sectorProjectsApi.attach(Number(projectId), savedOrderId);
      return ` Registada na obra ${project.name ?? ''}.`;
    } catch (e) {
      return ` Não foi possível associá-la à obra: ${e instanceof Error ? e.message : String(e)}`;
    }
  };
  return { enabled, projectId, setProjectId, attach };
}

export function OrderProjectField({ clientId, value, onChange }: { clientId: number | null; value: string; onChange: (v: string) => void }) {
  const projects = useApi([...KEY, 'list', clientId], () => sectorProjectsApi.list(clientId), { enabled: !!clientId });
  const options = [{ value: '', label: 'Sem obra' }, ...(projects.data ?? [])
    .filter((p) => p.active || String(p.id) === value)
    .map((p) => ({ value: String(p.id), label: `${p.name ?? ''} (${p.code ?? ''})` }))];
  return (
    <Select label="Obra / projecto" value={value} disabled={!clientId} options={options}
      hint={clientId ? 'Obra ou projecto do cliente: dá um extracto por obra' : 'Só para clientes identificados'}
      onChange={(e) => onChange(e.target.value)} />
  );
}
