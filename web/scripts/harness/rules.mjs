/** Regras do harness — uma responsabilidade por regra; o spec de cada uma está no campo `spec`. */
import { LANDING_RULES } from './landingRules.mjs';
const ARQ = 'docs/WEB_ARCHITECTURE_SPEC.md';
const UI = 'docs/WEB_UI_CONSISTENCY_SPEC.md';

const importsOf = (f) => [...f.text.matchAll(/^\s*(?:import|export)\b[^;]*?from\s+'([^']+)'/gms)].map((m) => ({ spec: m[1], line: f.text.slice(0, m.index).split('\n').length }));
const moduleOf = (rel) => rel.match(/^pages\/([^/]+)\//)?.[1] ?? null;
const lineAt = (f, idx) => f.text.slice(0, idx).split('\n').length;
const FIELD_TAGS = /^(Input|Select|PeriodSelect|EntitySelect|WarehouseSelect|EmployeeSelect|SearchInput|CurrencyField)$/;

/** Camadas e o que cada uma pode importar (ARQ §2). */
const LAYERS = [
  { name: 'pages', test: (r) => r.startsWith('pages/'), may: ['@/components/', '@/hooks/', '@/lib/', '@/api/', '@/auth/', '@/contracts/', '@/layout/'] },
  { name: 'components/ui', test: (r) => r.startsWith('components/ui/'), may: ['@/lib/', '@/layout/modules'] },
  { name: 'components/domain|sector', test: (r) => /^components\/(domain|sector)\//.test(r), may: ['@/components/', '@/hooks/', '@/lib/', '@/api/', '@/auth/', '@/contracts/'] },
  { name: 'hooks', test: (r) => r.startsWith('hooks/'), may: ['@/hooks/', '@/lib/', '@/api/', '@/auth/', '@/contracts/'] },
  { name: 'lib', test: (r) => r.startsWith('lib/'), may: ['@/lib/', '@/contracts/'] },
  { name: 'api', test: (r) => r.startsWith('api/'), may: ['@/api/', '@/auth/', '@/contracts/', '@/lib/'] },
];

export const RULES = [
  {
    id: 'ARQ-01', spec: ARQ, title: 'Módulos de páginas não se importam entre si (só o próprio módulo ou camadas partilhadas)',
    check({ files, report }) {
      for (const f of files) {
        const mod = moduleOf(f.rel); if (!mod) continue;
        for (const { spec, line } of importsOf(f)) {
          const other = spec.match(/^@\/pages\/([^/]+)/)?.[1] ?? (spec.startsWith('../') ? `${f.rel.split('/').slice(1, -1).concat(spec.split('/')).reduce((acc, p) => (p === '..' ? acc.slice(0, -1) : p === '.' ? acc : [...acc, p]), []).join('/')}`.split('/')[0] : null);
          if (other && other !== mod) report(this, f, line, `pages/${mod} importa de pages/${other} ('${spec}') — mover o partilhado para components/domain, hooks ou lib`);
        }
      }
    },
  },
  {
    id: 'ARQ-02', spec: ARQ, title: 'Cada camada só importa das camadas permitidas',
    check({ files, report }) {
      for (const f of files) {
        const layer = LAYERS.find((l) => l.test(f.rel)); if (!layer) continue;
        for (const { spec, line } of importsOf(f)) {
          if (!spec.startsWith('@/')) continue;
          if (layer.name === 'pages' && spec.startsWith('@/pages/')) continue; // tratado por ARQ-01
          if (!layer.may.some((p) => spec.startsWith(p))) report(this, f, line, `${layer.name} não pode importar '${spec}'`);
        }
      }
    },
  },
  {
    id: 'DRY-01', spec: ARQ, title: 'Ajudas canónicas definidas uma só vez (permissões, números, período, filtros, abas, menus)',
    check({ files, report }) {
      const CANON = { useIsAdmin: 'hooks/useAccess.ts', useIsManager: 'hooks/useAccess.ts', useCompanyId: 'hooks/useAccess.ts', useIsSeller: 'hooks/useAccess.ts', useSelfApproval: 'hooks/useAccess.ts',
        toNum: 'lib/number.ts', round2: 'lib/number.ts', inPeriod: 'lib/period.ts', periodRange: 'lib/period.ts', matchesPeriod: 'lib/period.ts', PERIOD_OPTIONS: 'lib/period.ts',
        FilterBar: 'components/ui/filters.tsx', Tabs: 'components/ui/tabs.tsx', Modal: 'components/ui/dialogs.tsx', ActionMenu: 'components/ui/menu.tsx', DataTable: 'components/ui/table.tsx' };
      for (const f of files) {
        for (const m of f.text.matchAll(/^(?:export\s+)?(?:function|const)\s+([A-Za-z_]\w*)\b/gm)) {
          const home = CANON[m[1]];
          if (home && f.rel !== home) report(this, f, lineAt(f, m.index), `'${m[1]}' redefinido — usar o de src/${home}`);
        }
      }
    },
  },
  {
    id: 'SRP-01', spec: ARQ, title: 'Ficheiros do kit de UI pequenos e com uma responsabilidade (≤ 300 linhas)',
    check({ files, report }) {
      for (const f of files) if (f.rel.startsWith('components/ui/') && f.lines.length > 300) report(this, f, 0, `${f.lines.length} linhas — dividir por responsabilidade`);
    },
  },
  {
    id: 'UI-01', spec: UI, title: 'Abas só através de <Tabs> (excesso vai para "Mais")',
    check({ files, report }) {
      for (const f of files) if (!f.rel.startsWith('components/ui/')) f.lines.forEach((l, i) => { if (/role=["']tab(list)?["']/.test(l)) report(this, f, i + 1, 'abas feitas à mão'); });
    },
  },
  {
    id: 'UI-02', spec: UI, title: 'Sem window.confirm/alert/prompt (usar ConfirmDialog/ReasonDialog/toast)',
    check({ files, report }) {
      for (const f of files) f.lines.forEach((l, i) => { if (/\b(window\.)?(confirm|alert|prompt)\(/.test(l) && !/\bon(Confirm)|\.confirm\(|Confirm\(/.test(l) && /window\.|^\s*(confirm|alert|prompt)\(/.test(l)) report(this, f, i + 1, l.trim().slice(0, 80)); });
    },
  },
  {
    id: 'UI-03', spec: UI, title: 'Campos com a altura canónica (sem h-N nem padding vertical próprio em campos)',
    check({ ts, files, report }) {
      // Pela árvore do TSX: o className pode estar noutra linha do elemento (a regra por linha deixava passar).
      // Excepção: o POS (caixa táctil) usa campos maiores de propósito, para o dedo (POS_QUICK_TENDER_AND_KEYBADGE_SPEC).
      for (const f of files) if ((f.rel.startsWith('pages/') || f.rel.startsWith('components/domain/')) && !f.rel.startsWith('pages/pos/')) {
        if (!f.rel.endsWith('.tsx')) continue;
        const src = f.ast();
        const visit = (n) => {
          if ((ts.isJsxSelfClosingElement(n) || ts.isJsxOpeningElement(n)) && FIELD_TAGS.test(n.tagName.getText())) {
            for (const a of n.attributes.properties) {
              if (!ts.isJsxAttribute(a) || a.name.getText() !== 'className' || !a.initializer) continue;
              const cls = a.initializer.getText();
              const bad = cls.match(/(?:^|[\s"'`])((?:h|min-h)-(?:\d+|\[[^\]]+\])|py-[\d.]+)(?=[\s"'`])/);
              if (bad) report(this, f, lineAt(f, a.getStart()), `${n.tagName.getText()} com '${bad[1]}' (a altura vem do kit: h-control)`);
            }
          }
          ts.forEachChild(n, visit);
        };
        visit(src);
      }
    },
  },
  {
    id: 'UI-04', spec: UI, title: 'Grelhas de várias colunas são responsivas (grid-cols-N com prefixo sm:/md:/lg:)',
    check({ files, report }) {
      for (const f of files) if (f.rel.startsWith('pages/')) f.lines.forEach((l, i) => {
        for (const m of l.matchAll(/className="([^"]*)"/g)) {
          const cls = m[1];
          if (/(^|\s)grid-cols-([2-9]|1[0-2])\b/.test(cls) && !/(^|\s)(sm|md|lg|xl):grid-cols-/.test(cls)) report(this, f, i + 1, `'${cls.slice(0, 60)}'`);
        }
      });
    },
  },
  {
    id: 'UI-05', spec: UI, title: 'Campos em linha: dois ou mais campos seguidos vivem em FilterBar, FormGrid ou .form-flow (nunca empilhados)',
    check({ ts, files, report }) {
      for (const f of files) {
        if (!f.rel.startsWith('pages/') || !f.rel.endsWith('.tsx')) continue;
        const src = f.ast();
        const visit = (n) => {
          if (ts.isJsxElement(n) && n.openingElement.tagName.getText() === 'div') {
            const clsAttr = n.openingElement.attributes.properties.find((a) => a.name?.getText() === 'className');
            const cls = clsAttr?.initializer?.getText() ?? '';
            const fields = n.children.filter((c) => (ts.isJsxElement(c) || ts.isJsxSelfClosingElement(c))
              && FIELD_TAGS.test((ts.isJsxElement(c) ? c.openingElement : c).tagName.getText()) && !/type="(checkbox|radio)"/.test(c.getText()));
            if (fields.length >= 2 && !/\b(flex|grid|form-flow)\b/.test(cls)) report(this, f, src.getLineAndCharacterOfPosition(n.getStart()).line + 1, `${fields.length} campos empilhados em <div ${cls}>`);
          }
          ts.forEachChild(n, visit);
        };
        visit(src);
      }
    },
  },
  {
    id: 'UI-08', spec: UI, title: 'Formulários só com a grelha canónica (FormGrid/.form-flow): sem grelhas de colunas feitas à mão nem larguras próprias',
    check({ ts, files, report }) {
      for (const f of files) {
        if (!/^(pages|components\/(domain|sector))\//.test(f.rel) || !f.rel.endsWith('.tsx')) continue;
        const src = f.ast();
        const visit = (n) => {
          if (ts.isJsxElement(n) && /^(div|fieldset|form)$/.test(n.openingElement.tagName.getText())) {
            const cls = n.openingElement.attributes.properties.find((a) => a.name?.getText() === 'className')?.initializer?.getText() ?? '';
            const fields = n.children.filter((c) => (ts.isJsxElement(c) || ts.isJsxSelfClosingElement(c))
              && FIELD_TAGS.test((ts.isJsxElement(c) ? c.openingElement : c).tagName.getText()) && /\blabel=/.test(c.getText().slice(0, 400)));
            if (fields.length >= 1 && /\bgrid-cols-/.test(cls)) report(this, f, src.getLineAndCharacterOfPosition(n.getStart()).line + 1, `campos numa grelha feita à mão (${cls.slice(0, 50)}) — usar <FormGrid>`);
          }
          ts.forEachChild(n, visit);
        };
        visit(src);
        f.lines.forEach((l, i) => { if (/containerClassName="[^"]*\bcol-span-/.test(l)) report(this, f, i + 1, 'col-span no campo — usar containerClassName="field-full"'); });
      }
    },
  },
  {
    id: 'UI-06', spec: UI, title: 'Sem emojis em nenhum ficheiro da aplicação (ícones do kit)',
    check({ files, report }) {
      // Nenhum emoji em lado nenhum do sistema (pedido do cliente): pictogramas, dingbats, ℹ, ▲▼, ⭐, ⏰ e o selector de emoji.
      const EMOJI = /[\u{1F000}-\u{1FAFF}\u{2600}-\u{27BF}\u{2B00}-\u{2BFF}\u{2139}\u{231A}-\u{23FF}\u{25A0}-\u{25FF}\u{FE0F}]/u;
      for (const f of files) f.lines.forEach((l, i) => { if (EMOJI.test(l.replace(/\/\/.*$/, '')) && !/^\s*(\/\/|\*|\/\*)/.test(l)) report(this, f, i + 1, l.trim().slice(0, 80)); });
    },
  },
  {
    id: 'UI-07', spec: UI, title: 'Cabeçalho canónico: cada página de topo usa <PageHeader>',
    check({ files, report }) {
      for (const f of files) if (/^pages\/[^/]+\/index\.tsx$/.test(f.rel) && !/PageHeader/.test(f.text)) report(this, f, 0, 'página sem PageHeader');
    },
  },
  {
    id: 'NET-01', spec: ARQ, title: 'Gravações sem rede respondem sempre com erro (mutações com networkMode \'always\')',
    check({ files, report }) {
      const main = files.find((f) => f.rel === 'main.tsx');
      if (main && !/mutations:\s*\{[^}]*networkMode:\s*'always'/.test(main.text)) report(this, main, 0, "QueryClient sem mutations.networkMode 'always' — sem rede, a gravação fica parada sem aviso");
      for (const f of files) f.lines.forEach((l, i) => { if (/networkMode:\s*'(online|offlineFirst)'/.test(l)) report(this, f, i + 1, "networkMode que pausa sem rede — usar 'always'"); });
    },
  },
  {
    id: 'MENU-01', spec: ARQ, title: 'Menus flutuantes ficam abertos ao deslocar o próprio menu',
    check({ files, report }) {
      const f = files.find((x) => x.rel === 'components/ui/popover.tsx');
      if (!f) return;
      if (/addEventListener\('scroll',\s*close\b/.test(f.text)) report(this, f, 0, "o scroll fecha o menu mesmo quando se desloca o próprio menu — ignorar o scroll dentro de [role=\"menu\"]");
      if (!/closest\('\[role="menu"\]'\)/.test(f.text)) report(this, f, 0, 'o tratamento do scroll não distingue o scroll dentro do menu');
    },
  },
  {
    id: 'UI-09', spec: UI, title: 'Acção principal da linha à vista: cada <SelectionBar> recebe primary',
    check({ files, report }) {
      for (const f of files) {
        if (!f.rel.startsWith('pages/')) continue;
        f.lines.forEach((l, i) => { if (/<SelectionBar\b/.test(l) && !/\bprimary=/.test(l)) report(this, f, i + 1, '<SelectionBar> sem primary — a acção principal fica escondida no menu'); });
      }
    },
  },
  {
    id: 'UI-10', spec: UI, title: 'Avisos no canto inferior esquerdo (não tapam os botões, que ficam à direita)',
    check({ files, report }) {
      const f = files.find((x) => x.rel === 'components/ui/toaster.tsx');
      if (f && !/<Toaster[^>]*position="bottom-left"/.test(f.text)) report(this, f, 0, 'o <Toaster> não está em bottom-left');
    },
  },
  {
    id: 'UI-11', spec: UI, title: 'Tabela e detalhe lado a lado só em ecrã largo: escolher uma linha mostra o detalhe (useRevealDetail)',
    check({ files, report }) {
      for (const f of files) {
        if (!f.rel.startsWith('pages/')) continue;
        f.lines.forEach((l, i) => {
          // A master-detail grid: two columns only from xl/2xl, so below that the detail sits under the table.
          if (/className="grid\b[^"]*\b2?xl:grid-cols-(\[|2\b)/.test(l) && /selectedKey=/.test(f.text) && !/ref=\{\w+\}/.test(l)) {
            report(this, f, i + 1, 'grelha tabela + detalhe sem ref de useRevealDetail — num ecrã estreito o detalhe fica fora de vista');
          }
        });
      }
    },
  },
  {
    id: 'UI-12', spec: UI, title: 'Todo o botão com texto tem ícone (explícito ou o da acção, components/ui/buttonIcons.tsx)',
    check({ files, report }) {
      const vocab = files.find((f) => f.rel === 'components/ui/buttonIcons.tsx');
      if (!vocab) return;
      const body = vocab.text.slice(vocab.text.indexOf('BY_VERB'));
      const verbs = new Set([...body.matchAll(/(?:^|[\s,{])'?([a-z-]+)'?:\s*HiOutline/gm)].map((m) => m[1]));
      const word = (l) => (l.trim().split(/\s+/)[0] ?? '').normalize('NFD').replace(/\p{M}+/gu, '').toLowerCase().replace(/[^a-z-]/g, '');
      // Valores e escolhas, não acções: ficam só com o texto (WEB_UI_CONSISTENCY_SPEC §6).
      const VALUES = new Set(['hoje', 'tudo', 'exacto', 'exato', 'contagem', 'introducao', '']);
      for (const f of files) {
        if (!f.rel.endsWith('.tsx')) continue;
        for (const m of f.text.matchAll(/>([^<{}>]+)<\/Button>/g)) {
          const open = f.text.lastIndexOf('<Button', m.index);
          if (open < 0 || /\bicon=/.test(f.text.slice(open, m.index))) continue;
          const w = word(m[1]);
          if (!verbs.has(w) && !VALUES.has(w) && /[a-z]/.test(w)) report(this, f, lineAt(f, m.index), `botão "${m[1].trim()}" sem ícone — dar icon ou juntar "${w}" a buttonIcons.tsx`);
        }
      }
    },
  },
  {
    id: 'UI-13', spec: UI, title: 'Botões, campos, listas e caixas de escolha vêm do kit components/ui (nada de <button>/<input>/<select>/<textarea> no ecrã)',
    check({ files, report }) {
      // One-off designs, closed list (WEB_UI_CONSISTENCY_SPEC §15): a new screen adds the control to the kit instead.
      const RAW_CONTROL_FILES = new Set(['auth/LoginPage.tsx', 'pages/plataforma/CompanyWizard.tsx', 'pages/pos/index.tsx', 'pages/dashboard/ManagerDashboard.tsx']);
      for (const f of files) {
        if (!f.rel.endsWith('.tsx') || f.rel.startsWith('components/ui/') || f.rel.startsWith('layout/') || RAW_CONTROL_FILES.has(f.rel)) continue;
        for (const m of f.text.matchAll(/<(button|input|select|textarea)[\s>]/g)) {
          const kit = { button: 'Button, Segmented, ChoiceTile ou LinkCard', input: 'Input, Checkbox, RowCheckbox ou FileButton', select: 'Select', textarea: 'Textarea' }[m[1]];
          report(this, f, lineAt(f, m.index), `<${m[1]}> escrito no ecrã — usar ${kit} de components/ui`);
        }
      }
    },
  },
  {
    id: 'SD-UI-01', spec: 'docs/PERMISSOES_PROFISSIONAIS_SPEC.md', title: 'Aprovar e rejeitar ficam desactivados, com a explicação, para quem criou o documento (disabledReason + useSelfApproval)',
    check({ ts, files, report }) {
      const REASON = 'Criado por si: tem de ser aprovado por outro Gestor ou por um Administrador.';
      const HOME = 'hooks/useAccess.ts';
      const DECISION = /^(Aprovar|Rejeitar)\b/;
      for (const f of files) {
        if (f.rel === HOME && !f.text.includes(REASON)) report(this, f, 0, `falta a explicação da SPEC §3.6: "${REASON}"`);
        if (f.rel !== HOME && f.text.includes('Criado por si:')) report(this, f, 0, `explicação repetida — usar useSelfApproval de src/${HOME}`);
        // The kit must keep the explanation reachable: a tooltip on the button and a line in the menus.
        if (/^components\/ui\/(button|menu)\.tsx$/.test(f.rel) && !/\bdisabledReason\b/.test(f.text)) report(this, f, 0, 'o kit deixou de mostrar disabledReason');
        if (!/^(pages|components\/domain)\//.test(f.rel) || !f.rel.endsWith('.tsx')) continue;
        const literals = (n) => (ts.isJsxText(n) || ts.isStringLiteralLike(n) ? [n.text.trim()] : n.getChildren().flatMap(literals));
        const missing = (n, label) => report(this, f, lineAt(f, n.getStart()), `"${label}" sem disabledReason — quem criou o documento não o decide`);
        const visit = (n) => {
          if ((ts.isJsxElement(n) || ts.isJsxSelfClosingElement(n)) && (n.openingElement ?? n).tagName.getText() === 'Button') {
            const attrs = (n.openingElement ?? n).attributes.properties;
            const attr = (name) => attrs.find((a) => a.name?.getText() === name);
            const texts = [...(n.children ?? []).flatMap(literals), ...(attr('title')?.initializer ? literals(attr('title').initializer) : [])];
            const label = texts.find((t) => DECISION.test(t));
            if (label && !attr('disabledReason')) missing(n, label);
          }
          if (ts.isObjectLiteralExpression(n)) {
            const prop = (name) => n.properties.find((p) => p.name?.getText() === name);
            const label = prop('label')?.initializer;
            if (label && ts.isStringLiteralLike(label) && DECISION.test(label.text) && prop('onClick') && !prop('disabledReason')) missing(n, label.text);
          }
          ts.forEachChild(n, visit);
        };
        visit(f.ast());
      }
    },
  },
  {
    id: 'AR-UI-01', spec: 'docs/PERMISSOES_PROFISSIONAIS_SPEC.md', title: 'Auditoria: o filtro "Recusas de permissão" usa a rota própria e só aparece ao Administrador (useIsAdmin)',
    check({ ts, files, report }) {
      const LABEL = 'Recusas de permissão';
      const API = 'api/modules/audit.ts';
      const TAB = 'pages/config/AuditLogTab.tsx';
      const api = files.find((f) => f.rel === API);
      const tab = files.find((f) => f.rel === TAB);
      if (!api) report(this, { rel: API, lines: [] }, 0, 'falta o cliente da Auditoria');
      if (!tab) report(this, { rel: TAB, lines: [] }, 0, 'falta o ecrã da Auditoria');
      if (!api || !tab) return;
      const method = api.text.match(/(\w+):\s*\([^)]*\)\s*=>\s*http\.get<[^(]*\('\/api\/audit\/permission-denials'/)?.[1];
      if (!method) report(this, api, 0, 'o cliente não chama /api/audit/permission-denials');
      else if (!tab.text.includes(`auditApi.${method}`)) report(this, tab, 0, `o filtro não usa auditApi.${method}`);
      const admin = tab.text.match(/const (\w+) = useIsAdmin\(\)/)?.[1];
      if (!admin) report(this, tab, 0, 'o ecrã não verifica o Administrador com useIsAdmin');
      // The option must sit in a branch rendered only when the administrator check holds.
      const adminOnly = (n) => {
        for (let child = n, p = n.parent; p; child = p, p = p.parent) {
          if (ts.isConditionalExpression(p) && p.whenTrue === child && p.condition.getText() === admin) return true;
          if (ts.isBinaryExpression(p) && p.operatorToken.kind === ts.SyntaxKind.AmpersandAmpersandToken && p.right === child && p.left.getText() === admin) return true;
        }
        return false;
      };
      let found = false;
      const visit = (n) => {
        if ((ts.isJsxText(n) || ts.isStringLiteralLike(n)) && n.text.trim() === LABEL) {
          found = true;
          if (!adminOnly(n)) report(this, tab, lineAt(tab, n.getStart()), `"${LABEL}" aparece a quem não é Administrador`);
        }
        ts.forEachChild(n, visit);
      };
      visit(tab.ast());
      if (!found) report(this, tab, 0, `falta o filtro "${LABEL}"`);
    },
  },
  {
    id: 'PC-UI-01', spec: 'docs/PERMISSOES_PROFISSIONAIS_SPEC.md', title: 'Perfis: matriz área × acção desenhada com a resposta do servidor, só do Administrador, com a origem e as diferenças assinaladas',
    check({ ts, files, report }) {
      const API = 'api/modules/companyRoles.ts';
      const USERS_API = 'api/modules/users.ts';
      const CONFIG = 'pages/config/index.tsx';
      const ACCESS = 'pages/config/AccessTab.tsx';
      const TAB = 'pages/config/RolesTab.tsx';
      const EDITOR = 'pages/config/RoleEditorDialog.tsx';
      const MATRIX = 'pages/config/PermissionMatrix.tsx';
      const USERS_TAB = 'pages/config/UsersTab.tsx';
      const expected = {
        [API]: [
          [/http\.get<[^(]*\('\/api\/company-roles'\)/, 'não lista os perfis'],
          [/http\.get<[^(]*\('\/api\/company-roles\/matrix'\)/, 'não pede a matriz ao servidor'],
          [/http\.post<[^(]*\('\/api\/company-roles'/, 'não cria perfis'],
          [/http\.put<[^(]*\(`\/api\/company-roles\/\$\{id\}`/, 'não altera perfis'],
          [/http\.delete\(`\/api\/company-roles\/\$\{id\}`\)/, 'não apaga perfis'],
        ],
        [USERS_API]: [[/\/company-role`, \{ companyRoleId \}/, 'não atribui um perfil da empresa a um utilizador']],
        [CONFIG]: [[/current === 'utilizadores' && admin && <AccessTab \/>/, 'Utilizadores & Permissões não abre só ao Administrador']],
        [ACCESS]: [[/label: 'Perfis'/, 'falta a aba "Perfis"'], [/<RolesTab \/>/, 'a aba "Perfis" não mostra os perfis']],
        [TAB]: [[/companyRolesApi\.list\b/, 'não lê os perfis'], [/companyRolesApi\.delete\b/, 'não apaga perfis'], [/<RoleEditorDialog\b/, 'não abre a matriz']],
        [EDITOR]: [[/companyRolesApi\.create\(/, 'não cria perfis'], [/companyRolesApi\.update\(/, 'não grava perfis'], [/<PermissionMatrix\b/, 'não mostra a matriz'], [/label="Perfil de base/, 'não mostra o perfil de base de origem']],
        [MATRIX]: [[/matrix\.areas/, 'as linhas não vêm do servidor'], [/matrix\.actions/, 'as colunas não vêm do servidor'], [/differsFromBase\(/, 'não assinala as diferenças do perfil de base'], [/administratorOnly/, 'não distingue as áreas só do Administrador']],
        [USERS_TAB]: [[/usersApi\.assignCompanyRole\(/, 'não deixa escolher um perfil da empresa'], [/\.companyRoleId/, 'não mostra o perfil da empresa de cada utilizador']],
      };
      for (const [rel, checks] of Object.entries(expected)) {
        const f = files.find((x) => x.rel === rel);
        if (!f) { report(this, { rel, lines: [] }, 0, 'ficheiro em falta'); continue; }
        for (const [pattern, message] of checks) if (!pattern.test(f.text)) report(this, f, 0, message);
      }
      // A second copy of the catalogue would drift from the server: no permission key is written on the role screens.
      const KEY = /^[a-z][a-zA-Z]*\.(view|create|update|cancel|approve|export|grantCredit|viewAll)$/;
      for (const f of files) {
        if (!f.rel.startsWith('pages/config/')) continue;
        const visit = (n) => {
          if (ts.isStringLiteralLike(n) && KEY.test(n.text)) report(this, f, lineAt(f, n.getStart()), `permissão "${n.text}" escrita no ecrã — usar a matriz do servidor`);
          ts.forEachChild(n, visit);
        };
        visit(f.ast());
      }
    },
  },
  {
    id: 'DSC-UI-01', spec: '../docs/DESCONTOS_SPEC.md', title: 'Campos de desconto passam por discountInput: nunca aceitam o sinal menos',
    check({ files, report }) {
      for (const f of files) {
        if (!f.rel.startsWith('pages/')) continue;
        for (const m of f.text.matchAll(/<Input\b[\s\S]*?\/>/g)) {
          const discount = /label="Desconto|discountPercentage|setPercentValue/.test(m[0]);
          if (discount && !m[0].includes('discountInput(')) report(this, f, lineAt(f, m.index), 'campo de desconto sem discountInput (lib/discount.ts)');
        }
      }
    },
  },
  {
    id: 'VS-UI-01', spec: '../docs/PERMISSOES_PROFISSIONAIS_SPEC.md', title: 'Listas de venda avisam quando só mostram os documentos do utilizador; nenhum ecrã filtra pelo criador',
    check({ files, report }) {
      const lists = ['pages/comercial/QuotationsTab.tsx', 'pages/comercial/OrdersTab.tsx', 'pages/comercial/InvoicesTab.tsx', 'pages/pos/SalesHistory.tsx'];
      for (const rel of lists) {
        const f = files.find((file) => file.rel === rel);
        if (!f) report(this, { rel }, 1, 'lista de venda em falta: actualizar a regra VS-UI-01');
        else if (!f.text.includes('<OwnDocumentsNotice />')) report(this, f, 1, 'lista de venda sem <OwnDocumentsNotice /> (SPEC §7.7)');
      }
      for (const f of files) {
        // Sales screens only; useSelfApproval (separation of duties, SPEC §3.6) reads the creator for another reason.
        if (!/^(pages\/(comercial|pos|dashboard)|components\/domain)\//.test(f.rel)) continue;
        for (const m of f.text.matchAll(/^(?!.*selfApproval).*?(?:createdBy[^;\n]*\b(?:username|useUsername)\b|\b(?:username|useUsername)\b[^;\n]*createdBy|\.filter\([^;\n]*createdBy)/gm)) {
          report(this, f, lineAt(f, m.index), 'filtro pelo criador no ecrã: é o servidor que decide (OwnDocumentsScope)');
        }
      }
    },
  },
  {
    id: 'CX-UI-01', spec: '../docs/CADASTRO_POR_CAIXAS_SPEC.md', title: 'Entradas de stock por caixas usam PackagingQuantityFields e deixam a conta ao servidor',
    check({ files, report }) {
      // Each stock-in screen and what it must use: the box fields and, for the manual entry, the server's sum.
      const entries = {
        'pages/stock/LevelsTab.tsx': ['<PackagingQuantityFields', 'registerPackagedEntry('],
        'pages/compras/OrdersTab.tsx': ['<PackageQuantityInput', '<PackagingCountCell'],
        'pages/compras/InvoicesTab.tsx': ['<PackageQuantityInput'],
        'pages/stock/TransfersTab.tsx': ['<PackageQuantityInput'],
        'components/domain/inventory.tsx': ['<PackagingQuantityFields'],
        'pages/comercial/DeliverySchedule.tsx': ['<PackagingCountCell'],
      };
      for (const [rel, needs] of Object.entries(entries)) {
        const f = files.find((file) => file.rel === rel);
        if (!f) { report(this, { rel }, 1, 'ecrã de entrada em falta: actualizar a regra CX-UI-01'); continue; }
        for (const need of needs) if (!f.text.includes(need)) report(this, f, 1, `entrada de stock sem ${need} (CADASTRO_POR_CAIXAS_SPEC §6)`);
        if (rel === 'pages/compras/OrdersTab.tsx' && (f.text.match(/<PackagingCountCell/g) ?? []).length < 3) {
          report(this, f, 1, 'conferência da recepção: boas, danificado e falta definitiva escrevem-se em caixas (SPEC §6.2)');
        }
        for (const m of f.text.matchAll(/\*\s*upb\b|\bupb\s*\*/g)) report(this, f, lineAt(f, m.index), 'conta de caixas feita no ecrã: usar lib/packaging.ts');
      }
    },
  },
  {
    id: 'UI-14', spec: UI, title: 'Campo de data com rótulo (sem rótulo aparece em branco no telemóvel)',
    check({ files, report }) {
      for (const f of files) {
        if (!f.rel.endsWith('.tsx')) continue;
        for (const m of f.text.matchAll(/<Input\b/g)) {
          const end = f.text.indexOf('/>', m.index);
          const tag = f.text.slice(m.index, end < 0 ? undefined : end);
          if (!/type="date"/.test(tag) || /\blabel=/.test(tag)) continue;
          const lineStart = f.text.lastIndexOf('\n', m.index) + 1;
          if (/<td\b/.test(f.text.slice(lineStart, m.index))) continue; // cell of an editing grid: the column names it
          report(this, f, lineAt(f, m.index), 'campo de data sem label — no Android mostra-se vazio e não se percebe o que é');
        }
      }
    },
  },
  ...LANDING_RULES,
];
