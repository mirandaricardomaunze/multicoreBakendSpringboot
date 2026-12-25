/** "Nova conta" dialog: opens a cash drawer or a bank account in the active company. */
import { useState } from 'react';
import { Button, Input, Modal, Select } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { financeApi } from '@/api/modules/finance';
import type { TreasuryAccountType } from '@/contracts/generated';

const TYPE_OPTIONS = [
  { value: 'CASH', label: 'Caixa (dinheiro na loja)' },
  { value: 'BANK', label: 'Banco' },
];

export function OpenAccountDialog({ onClose }: { onClose: () => void }) {
  const [name, setName] = useState('');
  const [type, setType] = useState<TreasuryAccountType>('CASH');
  const [accountNumber, setAccountNumber] = useState('');
  const bank = type === 'BANK';

  const save = useAction(() => {
    const trimmedName = name.trim();
    if (!trimmedName) throw new Error('Indique o nome da conta.');
    if (bank && !accountNumber.trim()) throw new Error('Indique o número da conta ou NIB.');
    return financeApi.openAccount({ name: trimmedName, accountType: type, accountNumber: bank ? accountNumber.trim() : null });
  }, {
    success: (account) => `Conta «${account.name}» aberta.`,
    // The POS reads the same accounts under its own key.
    invalidate: [['finance'], ['pos']],
    onSuccess: onClose,
  });

  return (
    <Modal open onClose={onClose} title="Nova conta de tesouraria" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Abrir conta</Button></>}>
      <form className="space-y-3" onSubmit={(e) => { e.preventDefault(); save.mutate(); }}>
        <Select label="Tipo" value={type} onChange={(e) => setType(e.target.value as TreasuryAccountType)} options={TYPE_OPTIONS} />
        <Input label="Nome" required autoFocus value={name} onChange={(e) => setName(e.target.value)}
          placeholder={bank ? 'Ex.: BCI, Millennium bim' : 'Ex.: Caixa da loja'} maxLength={120} />
        {bank && <Input label="Número da conta ou NIB" required value={accountNumber} onChange={(e) => setAccountNumber(e.target.value)} maxLength={60} />}
        <p className="text-xs text-muted">A conta abre com saldo zero. Os movimentos entram pelas vendas, recebimentos e pagamentos.</p>
      </form>
    </Modal>
  );
}
