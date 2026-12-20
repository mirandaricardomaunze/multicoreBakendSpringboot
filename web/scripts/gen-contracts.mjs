#!/usr/bin/env node
/**
 * Gera tipos TypeScript a partir dos contratos HTTP Java (módulo `contracts` do manager).
 *
 * O backend corre com `fail-on-unknown-properties=true`: a web tem de enviar exactamente os
 * campos dos records. Por isso os tipos não são escritos à mão — são gerados daqui.
 *
 * Regras de mapeamento:
 *  - primitivos Java (int, long, double, boolean) → obrigatórios e não nulos;
 *  - tipos de referência → opcionais e possivelmente null (`campo?: T | null`);
 *  - BigDecimal/BigInteger → number (o Jackson serializa como número);
 *  - datas/horas → string ISO;
 *  - enums → união de literais + array `<Nome>Values`.
 *
 * Uso: node scripts/gen-contracts.mjs <raiz java dos contracts> <ficheiro de saída>
 */
import fs from 'node:fs';
import path from 'node:path';

const [, , srcRoot = '../contracts/src/main/java', outFile = 'src/contracts/generated.ts'] = process.argv;

function walk(dir) {
  return fs.readdirSync(dir, { withFileTypes: true }).flatMap((e) => {
    const p = path.join(dir, e.name);
    return e.isDirectory() ? walk(p) : e.name.endsWith('.java') ? [p] : [];
  });
}

/** Remove comentários mantendo strings intactas. */
function stripComments(src) {
  let out = '';
  for (let i = 0; i < src.length; i++) {
    const c = src[i], n = src[i + 1];
    if (c === '"' || c === "'") {
      // text block """
      if (c === '"' && src.startsWith('"""', i)) {
        const end = src.indexOf('"""', i + 3);
        out += '""'; i = end + 2; continue;
      }
      let j = i + 1;
      while (j < src.length && src[j] !== c) { if (src[j] === '\\') j++; j++; }
      out += src.slice(i, j + 1); i = j; continue;
    }
    if (c === '/' && n === '/') { while (i < src.length && src[i] !== '\n') i++; out += '\n'; continue; }
    if (c === '/' && n === '*') { const end = src.indexOf('*/', i + 2); i = end + 1; out += ' '; continue; }
    out += c;
  }
  return out;
}

/** Remove strings (já sem comentários) para não confundir contagem de chavetas/parênteses. */
function blankStrings(src) {
  return src.replace(/"(?:\\.|[^"\\])*"/g, '""').replace(/'(?:\\.|[^'\\])*'/g, "''");
}

function matchClose(src, openIdx, open, close) {
  let depth = 0;
  for (let i = openIdx; i < src.length; i++) {
    if (src[i] === open) depth++;
    else if (src[i] === close) { depth--; if (depth === 0) return i; }
  }
  return -1;
}

function splitTopLevel(s, sep = ',') {
  const parts = []; let depth = 0, cur = '';
  for (const ch of s) {
    if ('(<[{'.includes(ch)) depth++;
    else if (')>]}'.includes(ch)) depth--;
    if (ch === sep && depth === 0) { parts.push(cur); cur = ''; } else cur += ch;
  }
  if (cur.trim()) parts.push(cur);
  return parts.map((p) => p.trim()).filter(Boolean);
}

function stripAnnotations(s) {
  let out = '', i = 0;
  while (i < s.length) {
    if (s[i] === '@') {
      i++;
      while (i < s.length && /[\w.]/.test(s[i])) i++;
      while (i < s.length && /\s/.test(s[i])) i++;
      if (s[i] === '(') { i = matchClose(s, i, '(', ')') + 1; }
      continue;
    }
    out += s[i++];
  }
  return out.replace(/\bfinal\b/g, '').trim();
}

const types = new Map(); // fqn -> {kind, simple, module, fields|values, generics, file}
const fileCtx = new Map(); // file -> {pkg, imports: Map(simple->fqn), nested: Map(simple->fqn)}

function moduleOf(pkg) {
  const m = pkg.match(/erp\.(?:modules|architecture)\.([a-z0-9]+)/);
  return m ? m[1] : 'core';
}

function parseFile(file) {
  const raw = blankStrings(stripComments(fs.readFileSync(file, 'utf8')));
  const pkg = (raw.match(/package\s+([\w.]+)\s*;/) || [])[1] || '';
  const imports = new Map();
  for (const m of raw.matchAll(/import\s+(?!static)([\w.]+)\s*;/g)) {
    imports.set(m[1].split('.').pop(), m[1]);
  }
  const nested = new Map();
  fileCtx.set(file, { pkg, imports, nested });

  // Percorre declarações de tipo com a sua cadeia de pais para construir FQNs.
  const declRe = /\b(record|enum|class|interface)\s+([A-Z]\w*)\s*(<[^>{(]*>)?/g;
  const scopes = []; // {name, end}
  let m;
  while ((m = declRe.exec(raw))) {
    const [, kind, name, generics] = m;
    while (scopes.length && scopes[scopes.length - 1].end < m.index) scopes.pop();
    const chain = scopes.map((s) => s.name);
    const fqn = [pkg, ...chain, name].join('.');
    nested.set(name, fqn);
    let bodyOpen, end;
    if (kind === 'record') {
      const pOpen = raw.indexOf('(', m.index + m[0].length - 1);
      const pClose = matchClose(raw, pOpen, '(', ')');
      const params = raw.slice(pOpen + 1, pClose);
      bodyOpen = raw.indexOf('{', pClose);
      end = matchClose(raw, bodyOpen, '{', '}');
      const fields = splitTopLevel(params).map((p) => {
        const clean = stripAnnotations(p).replace(/\s+/g, ' ');
        const idx = clean.lastIndexOf(' ');
        let type = clean.slice(0, idx).trim(), fname = clean.slice(idx + 1).trim();
        if (type.endsWith('...')) type = type.slice(0, -3) + '[]';
        return { name: fname, type };
      }).filter((f) => f.name && f.type);
      types.set(fqn, { kind, simple: name, module: moduleOf(pkg), fields, generics: parseGenerics(generics), file });
    } else {
      bodyOpen = raw.indexOf('{', m.index);
      end = matchClose(raw, bodyOpen, '{', '}');
      if (kind === 'enum') {
        const body = raw.slice(bodyOpen + 1, end);
        let constPart = body; let depth = 0;
        for (let i = 0; i < body.length; i++) {
          const ch = body[i];
          if ('({'.includes(ch)) depth++; else if (')}'.includes(ch)) depth--;
          else if (ch === ';' && depth === 0) { constPart = body.slice(0, i); break; }
        }
        const values = splitTopLevel(constPart).map((c) => stripAnnotations(c).match(/^([A-Z_][A-Z0-9_]*)/)?.[1]).filter(Boolean);
        types.set(fqn, { kind, simple: name, module: moduleOf(pkg), values, file });
      }
    }
    scopes.push({ name, end });
    declRe.lastIndex = bodyOpen + 1;
  }
}

function parseGenerics(g) {
  if (!g) return [];
  return splitTopLevel(g.slice(1, -1)).map((x) => x.split(/\s+/)[0]);
}

const files = walk(srcRoot);
files.forEach(parseFile);

// Nomes TS: simples quando únicos; com prefixo do módulo quando colidem.
const bySimple = new Map();
for (const [fqn, t] of types) {
  if (!bySimple.has(t.simple)) bySimple.set(t.simple, []);
  bySimple.get(t.simple).push(fqn);
}
const cap = (s) => s[0].toUpperCase() + s.slice(1);
for (const [simple, fqns] of bySimple) {
  if (fqns.length === 1) { types.get(fqns[0]).ts = simple; continue; }
  const used = new Set();
  for (const fqn of fqns) {
    const t = types.get(fqn);
    const parts = fqn.split('.');
    const outer = parts.length >= 2 && /^[A-Z]/.test(parts[parts.length - 2]) ? parts[parts.length - 2] : '';
    let name = cap(t.module) + (outer ? outer : '') + simple;
    while (used.has(name)) name += '_';
    used.add(name); t.ts = name;
  }
}

const PRIMS = { int: 'number', long: 'number', short: 'number', byte: 'number', double: 'number', float: 'number', boolean: 'boolean', char: 'string' };
const SCALARS = {
  String: 'string', Character: 'string', UUID: 'string', CharSequence: 'string',
  Long: 'number', Integer: 'number', Short: 'number', Byte: 'number', Double: 'number', Float: 'number',
  BigDecimal: 'number', BigInteger: 'number', Number: 'number',
  Boolean: 'boolean',
  LocalDate: 'string', LocalDateTime: 'string', LocalTime: 'string', Instant: 'string', OffsetDateTime: 'string',
  ZonedDateTime: 'string', YearMonth: 'string', Year: 'number', Duration: 'string', DayOfWeek: 'string', Month: 'string',
  Object: 'unknown', JsonNode: 'unknown', Void: 'void',
};

function resolveRef(name, file, generics) {
  if (generics.includes(name)) return name;
  const simple = name.split('.').pop();
  const ctx = fileCtx.get(file);
  const candidates = [];
  if (name.includes('.')) {
    // Outer.Inner ou fqn
    for (const [fqn] of types) if (fqn.endsWith('.' + name)) candidates.push(fqn);
  }
  if (ctx.nested.has(simple)) candidates.push(ctx.nested.get(simple));
  if (ctx.imports.has(simple)) candidates.push(ctx.imports.get(simple));
  // import de classe exterior: import a.b.Outer; usar Outer.Inner — coberto acima
  candidates.push(ctx.pkg + '.' + simple);
  for (const c of candidates) if (types.has(c)) return types.get(c).ts;
  // nested de um import: import x.Outer; referência Inner dentro de Outer
  for (const [, fqn] of ctx.imports) if (types.has(fqn + '.' + simple)) return types.get(fqn + '.' + simple).ts;
  const all = bySimple.get(simple);
  if (all && all.length === 1) return types.get(all[0]).ts;
  return null;
}

const unresolved = new Set();
function tsType(javaType, file, generics) {
  const t = javaType.trim();
  if (t.endsWith('[]')) {
    const inner = t.slice(0, -2);
    if (inner === 'byte') return 'string';
    return `${wrap(tsType(inner, file, generics))}[]`;
  }
  if (PRIMS[t]) return PRIMS[t];
  if (t === '?' || t.startsWith('? ')) return 'unknown';
  const g = t.match(/^([\w.]+)\s*<(.*)>$/s);
  if (g) {
    const base = g[1].split('.').pop();
    const args = splitTopLevel(g[2]).map((a) => tsType(a.replace(/^\?\s*extends\s+/, ''), file, generics));
    if (['List', 'Set', 'Collection', 'Iterable', 'SortedSet', 'LinkedHashSet', 'ArrayList', 'HashSet'].includes(base)) return `${wrap(args[0])}[]`;
    if (['Map', 'LinkedHashMap', 'HashMap', 'SortedMap', 'TreeMap', 'EnumMap'].includes(base)) return `Record<string, ${args[1]}>`;
    if (base === 'Optional') return args[0];
    const ref = resolveRef(g[1], file, generics);
    if (ref) return `${ref}<${args.join(', ')}>`;
    unresolved.add(t); return 'unknown';
  }
  const simple = t.split('.').pop();
  if (SCALARS[simple] && !resolveRefStrict(t, file)) return SCALARS[simple];
  if (['List', 'Set', 'Collection'].includes(simple)) return 'unknown[]';
  if (simple === 'Map') return 'Record<string, unknown>';
  const ref = resolveRef(t, file, generics);
  if (ref) return ref;
  unresolved.add(t); return 'unknown';
}
function resolveRefStrict(t, file) {
  const ctx = fileCtx.get(file);
  const simple = t.split('.').pop();
  return ctx.nested.has(simple) && types.has(ctx.nested.get(simple));
}
const wrap = (s) => (/[|&\s]/.test(s) && !/^Record</.test(s) ? `(${s})` : s);

let out = `/* eslint-disable */\n// GERADO AUTOMATICAMENTE por scripts/gen-contracts.mjs a partir de manager/contracts.\n// NÃO EDITAR À MÃO — correr \`npm run gen:contracts\` depois de mudar os contratos Java.\n// Campos de tipo referência em Java podem vir a null: por isso são opcionais e \`| null\`.\n\n`;
const sorted = [...types.values()].sort((a, b) => a.ts.localeCompare(b.ts));
for (const t of sorted) {
  const src = path.relative(srcRoot, t.file).replace(/\\/g, '/');
  if (t.kind === 'enum') {
    const vals = t.values.length ? t.values.map((v) => `'${v}'`).join(' | ') : 'string';
    out += `/** ${src} */\nexport type ${t.ts} = ${vals};\nexport const ${t.ts}Values = [${t.values.map((v) => `'${v}'`).join(', ')}] as const;\n\n`;
  } else {
    const gen = t.generics.length ? `<${t.generics.join(', ')}>` : '';
    out += `/** ${src} */\nexport interface ${t.ts}${gen} {\n`;
    for (const f of t.fields) {
      const ts = tsType(f.type, t.file, t.generics);
      const prim = PRIMS[f.type.trim()];
      out += prim ? `  ${f.name}: ${ts};\n` : `  ${f.name}?: ${ts} | null;\n`;
    }
    out += `}\n\n`;
  }
}
fs.mkdirSync(path.dirname(outFile), { recursive: true });
fs.writeFileSync(outFile, out, 'utf8');
const records = sorted.filter((t) => t.kind === 'record').length;
const enums = sorted.filter((t) => t.kind === 'enum').length;
console.log(`Gerados ${records} records e ${enums} enums de ${files.length} ficheiros → ${outFile}`);
if (unresolved.size) console.log(`Tipos não resolvidos (→ unknown): ${[...unresolved].slice(0, 40).join(', ')}${unresolved.size > 40 ? ' …' : ''}`);
