/**
 * Caixa «Publicar na loja online» — OnlineShopPublishBox do desktop.
 * Lê o estado no servidor e só grava (PUT /api/online-shop/products/{id}/published) quando o valor mudou;
 * o formulário do artigo chama `pendingSave()` depois de gravar o artigo, como no desktop.
 */
import { useCallback, useEffect, useState } from 'react';
import { Checkbox } from '@/components/ui';
import { onlineShopApi } from '@/api/modules/onlineShop';
import { errorText } from '@/api/http';

export const ONLINE_SHOP_PUBLISH_LABEL = 'Publicar na loja online';
export const ONLINE_SHOP_NEW_PRODUCT_HINT = 'Grave o artigo antes de o publicar na loja online.';

export function useOnlineShopPublish(productId: number | null | undefined) {
  const [server, setServer] = useState<boolean | null>(null);
  const [checked, setChecked] = useState(false);
  const [hint, setHint] = useState<string | null>(null);
  useEffect(() => {
    setServer(null); setChecked(false); setHint(productId == null ? ONLINE_SHOP_NEW_PRODUCT_HINT : null);
    if (productId == null) return;
    let alive = true;
    onlineShopApi.isPublished(productId)
      .then((p) => { if (alive) { setServer(p); setChecked(p); } })
      .catch((e) => alive && setHint(errorText(e) || 'Não foi possível ler o estado na loja online.'));
    return () => { alive = false; };
  }, [productId]);
  const pendingSave = useCallback(async (id: number | null | undefined = productId) => {
    if (id == null || id !== productId || server == null || checked === server) return;
    await onlineShopApi.setPublished(id, checked);
    setServer(checked);
  }, [productId, server, checked]);
  return { checked, setChecked, enabled: server != null, hint, dirty: server != null && checked !== server, pendingSave };
}

export function OnlineShopPublishBox({ state }: { state: ReturnType<typeof useOnlineShopPublish> }) {
  return (
    <div title={state.hint ?? undefined} className={state.enabled ? '' : 'opacity-60'}>
      <Checkbox label={ONLINE_SHOP_PUBLISH_LABEL} checked={state.checked} disabled={!state.enabled} onChange={state.setChecked} />
      {state.hint && <p className="text-xs text-muted">{state.hint}</p>}
    </div>
  );
}
