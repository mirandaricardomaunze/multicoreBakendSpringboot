/**
 * Harness de arquitectura e consistência de UI do manager-web (equivalente web dos *HarnessTest do manager).
 * Cada regra tem um ID e aponta para a secção do spec que a define:
 *   docs/WEB_ARCHITECTURE_SPEC.md (ARQ-*, DRY-*, SRP-*)   docs/WEB_UI_CONSISTENCY_SPEC.md (UI-*)
 *
 *   npm run harness          → falha (exit 1) se alguma regra for violada
 * Excepção pontual e justificada: comentário `harness-allow: <ID> <motivo>` na própria linha ou na anterior.
 */
import { readFileSync, readdirSync, statSync } from 'node:fs';
import { join, relative, sep } from 'node:path';
import { createRequire } from 'node:module';
import { RULES } from './rules.mjs';

const require = createRequire(import.meta.url);
const ts = require('typescript');
const ROOT = new URL('../../', import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1');
const SRC = join(ROOT, 'src');

function walk(dir) {
  return readdirSync(dir).flatMap((n) => {
    const p = join(dir, n);
    return statSync(p).isDirectory() ? walk(p) : /\.(ts|tsx)$/.test(n) ? [p] : [];
  });
}

const files = walk(SRC).map((abs) => {
  const rel = relative(SRC, abs).split(sep).join('/');
  const text = readFileSync(abs, 'utf8');
  return { abs, rel, text, lines: text.split(/\r?\n/), ast: () => ts.createSourceFile(abs, text, ts.ScriptTarget.Latest, true, abs.endsWith('.tsx') ? ts.ScriptKind.TSX : ts.ScriptKind.TS) };
});

const violations = [];
const allowed = (file, line, id) => [line - 1, line - 2].some((i) => i >= 0 && new RegExp(`harness-allow:\\s*${id}\\b`).test(file.lines[i] ?? ''));
const ctx = {
  ts, files, root: ROOT,
  report(rule, file, line, message) {
    if (line && allowed(file, line, rule.id)) return;
    violations.push({ id: rule.id, spec: rule.spec, where: `${file.where ?? `src/${file.rel}`}${line ? `:${line}` : ''}`, message });
  },
};

for (const rule of RULES) await rule.check(ctx);

const byRule = new Map(RULES.map((r) => [r.id, []]));
for (const v of violations) byRule.get(v.id).push(v);
for (const r of RULES) {
  const list = byRule.get(r.id);
  console.log(`${list.length ? '✗' : '✓'} ${r.id.padEnd(7)} ${r.title}${list.length ? `  (${list.length})` : ''}`);
  for (const v of list.slice(0, 25)) console.log(`    ${v.where}  ${v.message}`);
  if (list.length > 25) console.log(`    … mais ${list.length - 25}`);
}
console.log(violations.length ? `\nHarness: ${violations.length} violação(ões). Ver ${[...new Set(violations.map((v) => v.spec))].join(', ')}.` : '\nHarness: todas as regras cumpridas.');
process.exit(violations.length ? 1 : 0);
