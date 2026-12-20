/**
 * Importar Extracto Bancário — BankStatementImportDialog do desktop.
 * O desktop lê o CSV (ficheiro ou colado) no cliente e envia ImportBankStatementRequest em JSON; a web faz o mesmo.
 */
import { useRef, useState } from 'react';
import { HiOutlineFolderOpen } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Button, FormGrid, Input, Modal, Textarea } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { bankReconciliationApi } from '@/api/modules/financeReconciliation';
import type { BankStatementItemImportDTO, ImportBankStatementRequest, TreasuryAccountDTO } from '@/contracts/generated';
import { firstDayOfMonth, today } from '@/lib/format';
import { parseAmount, parseDate } from './shared';

function parseCsvLines(raw: string): BankStatementItemImportDTO[] {
  const result: BankStatementItemImportDTO[] = [];
  const now = today();
  for (const line of raw.split(/\r?\n/)) {
    const clean = line.trim();
    if (!clean || clean.startsWith('#') || clean.toLowerCase().startsWith('data')) continue;
    const sep = clean.includes(';') ? ';' : clean.includes(',') ? ',' : '\t';
    const tokens = clean.split(sep).map((t) => {
      let token = t.trim();
      if (token.length >= 2 && token.startsWith('"') && token.endsWith('"')) token = token.slice(1, -1).trim();
      return token;
    });
    if (tokens.length >= 3) {
      const date = parseDate(tokens[0], now);
      const reference = tokens.length >= 4 && tokens[2] ? tokens[2] : null;
      const amount = (tokens.length >= 4 ? parseAmount(tokens[3]) : parseAmount(tokens[2])) ?? 0;
      result.push({ transactionDate: date, valueDate: date, description: tokens[1], reference, amount, balanceAfter: null });
    } else if (tokens.length === 2) {
      result.push({ transactionDate: parseDate(tokens[0], now), valueDate: now, description: '(movimento bancário)', reference: null, amount: parseAmount(tokens[1]) ?? 0, balanceAfter: null });
    }
  }
  return result;
}

export function ImportStatementDialog({ account, onClose }: { account: TreasuryAccountDTO; onClose: () => void }) {
  const fileRef = useRef<HTMLInputElement>(null);
  const [ref, setRef] = useState(`EXT-${today().slice(0, 7)}`);
  const [start, setStart] = useState(firstDayOfMonth());
  const [end, setEnd] = useState(today());
  const [opening, setOpening] = useState('0.00');
  const [closing, setClosing] = useState('0.00');
  const [csv, setCsv] = useState(`# Formato: Data;Descrição;Referência;Valor\n${today()};Depósito Cliente ABC;DEP-9988;25000.00\n${today()};Comissão de Manutenção;;-150.00`);

  const save = useAction((req: ImportBankStatementRequest) => bankReconciliationApi.importStatement(req), {
    success: `Extracto «${ref.trim()}» importado na conta ${account.name}.`,
    invalidate: [['finance', 'reconciliation']], onSuccess: onClose,
  });

  const submit = () => {
    const items = parseCsvLines(csv);
    if (items.length === 0) { toast.error('Nenhuma linha de movimento válida foi detectada no extracto.'); return; }
    save.mutate({
      treasuryAccountId: account.id!, statementReference: ref.trim(),
      startDate: parseDate(start, firstDayOfMonth()), endDate: parseDate(end, today()),
      openingBalance: parseAmount(opening) ?? 0, closingBalance: parseAmount(closing) ?? 0, items,
    });
  };

  const loadFile = async (f: File | undefined) => {
    if (!f) return;
    try { setCsv(await f.text()); } catch { toast.error('Não foi possível ler o ficheiro.'); }
  };

  return (
    <Modal open onClose={onClose} title="Importar Extracto Bancário" size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Importar e Validar</Button></>}>
      <p className="mb-3 text-sm text-muted">Carregue o ficheiro oficial ou cole os movimentos do extracto — conta {account.name}</p>
      <div className="form-flow">
        <Input label="Referência do Extracto" value={ref} onChange={(e) => setRef(e.target.value)} />
        <FormGrid>
          <Input label="Início" type="date" value={start} onChange={(e) => setStart(e.target.value)} />
          <Input label="Fim" type="date" value={end} onChange={(e) => setEnd(e.target.value)} />
          <Input label="Saldo Inicial" inputMode="decimal" value={opening} onChange={(e) => setOpening(e.target.value)} />
          <Input label="Saldo Final" inputMode="decimal" value={closing} onChange={(e) => setClosing(e.target.value)} />
        </FormGrid>
        <div className="flex flex-wrap items-center justify-between gap-x-3 gap-y-2">
          <span className="text-xs font-medium text-slate-600 dark:text-slate-300">Linhas do Extracto</span>
          <Button size="sm" variant="outline" icon={<HiOutlineFolderOpen />} onClick={() => fileRef.current?.click()}>Carregar Ficheiro CSV</Button>
          <input ref={fileRef} type="file" accept=".csv,.txt" className="hidden" onChange={(e) => { loadFile(e.target.files?.[0]); e.target.value = ''; }} />
        </div>
        <Textarea value={csv} onChange={(e) => setCsv(e.target.value)} className="min-h-[200px] font-mono text-xs" />
        <p className="text-xs text-muted">Suporta BIM, BCI, Standard Bank e Moza (CSV delimitado por «;», «,» ou tabulação).</p>
      </div>
    </Modal>
  );
}
