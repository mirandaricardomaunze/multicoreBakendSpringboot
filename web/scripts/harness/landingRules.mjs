/** Public page rules (docs/WEB_ARCHITECTURE_SPEC.md §6): source of truth, decoupling, security, assets, code language. */
import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { pathToFileURL } from 'node:url';

const ARQ = 'docs/WEB_ARCHITECTURE_SPEC.md';
const LANDING_SOURCES = ['landing/content.mjs', 'landing/render.mjs', 'landing/icons.mjs'];
/** Portuguese words once used as names in the landing code: names must be in English (spec §6.5). */
const PORTUGUESE_NAMES = /\b(cena|inclinad\w*|flutua\w*|cartao|foto|surge|subir|descer|frases?|botao|botoes|pagina|titulo|alvo|passo|letras|apagar|proxima|blocos?|actualizar|comportamento|seguinte|maquina|escrever|escondido|caixa|painel|telemovel|equipa|pessoas)\b/i;

/** web/ files outside src/ that the landing rules read; `where` is what the report prints. */
const rootFile = (root, rel) => {
  const text = readFileSync(join(root, rel), 'utf8');
  return { rel, where: rel, text, lines: text.split(/\r?\n/) };
};
const lineOf = (file, index) => file.text.slice(0, index).split('\n').length;
const importsIn = (text) => [...text.matchAll(/^\s*(?:import|export)\b[^;]*?from\s+['"]([^'"]+)['"]/gm)].map((m) => ({ spec: m[1], index: m.index }));

export const LANDING_RULES = [
  {
    id: 'LAND-01', spec: ARQ, title: 'index.html é gerado de landing/ (fonte única): nunca editado à mão',
    async check({ root, report }) {
      const { CONTENT } = await import(pathToFileURL(join(root, 'landing/content.mjs')).href);
      const { render } = await import(pathToFileURL(join(root, 'landing/render.mjs')).href);
      const page = rootFile(root, 'index.html');
      if (page.text.replace(/\r\n/g, '\n') !== render(CONTENT)) report(this, page, 0, 'desactualizado: correr npm run landing');
    },
  },
  {
    id: 'LAND-02', spec: ARQ, title: 'Página pública e aplicação desacopladas (nenhuma importa a outra)',
    check({ root, files, report }) {
      for (const f of files) {
        const inLanding = f.rel.startsWith('landing/');
        for (const { spec, index } of importsIn(f.text)) {
          const touchesLanding = /(^|\/)landing\//.test(spec) || spec.startsWith('@/landing');
          if (inLanding && !/^\.\/[\w.-]+$/.test(spec)) report(this, f, lineOf(f, index), `src/landing só importa de src/landing ('${spec}')`);
          if (!inLanding && touchesLanding) report(this, f, lineOf(f, index), `a aplicação não importa a página pública ('${spec}')`);
        }
      }
      for (const rel of LANDING_SOURCES) {
        const f = rootFile(root, rel);
        for (const { spec, index } of importsIn(f.text)) {
          if (!/^\.\/[\w.-]+\.mjs$/.test(spec)) report(this, f, lineOf(f, index), `landing/ só importa de landing/ ('${spec}')`);
        }
      }
    },
  },
  {
    id: 'LAND-03', spec: ARQ, title: 'Página pública segura: sem formulários nem recursos de terceiros, um só script próprio',
    check({ root, files, report }) {
      const page = rootFile(root, 'index.html');
      for (const m of page.text.matchAll(/<(form|iframe|object|embed)\b/gi)) report(this, page, lineOf(page, m.index), `<${m[1]}> não é permitido`);
      for (const m of page.text.matchAll(/<(script|link|img|source)\b[^>]*\b(?:src|href)="([^"]*)"/gi)) {
        if (!m[2].startsWith('/') || m[2].startsWith('//')) report(this, page, lineOf(page, m.index), `<${m[1]}> fora do próprio site: ${m[2]}`);
      }
      const scripts = [...page.text.matchAll(/<script\b[^>]*>/gi)];
      if (scripts.length !== 1 || !/src="\/src\/landing\/main\.ts"/.test(scripts[0]?.[0] ?? '')) report(this, page, 0, 'o único script permitido é /src/landing/main.ts');
      for (const m of page.text.matchAll(/<a\b[^>]*href="([^"]*)"/gi)) {
        const ok = /^(\/|#|tel:|mailto:|https:\/\/wa\.me\/)/.test(m[1]);
        if (!ok) report(this, page, lineOf(page, m.index), `link externo não previsto: ${m[1]}`);
        if (/target="_blank"/.test(m[0]) && !/rel="noopener noreferrer"/.test(m[0])) report(this, page, lineOf(page, m.index), 'target="_blank" sem rel="noopener noreferrer"');
      }
      for (const f of files.filter((x) => x.rel.startsWith('landing/'))) {
        for (const m of f.text.matchAll(/\b(fetch|XMLHttpRequest|WebSocket|eval|innerHTML|outerHTML|insertAdjacentHTML|document\.write)\b/g)) {
          report(this, f, lineOf(f, m.index), `'${m[1]}' não é permitido no script da página pública`);
        }
      }
    },
  },
  {
    id: 'LAND-04', spec: ARQ, title: 'Imagens da página pública: alt, largura e altura; sem ficheiros em falta nem sobrando',
    check({ root, report }) {
      const page = rootFile(root, 'index.html');
      const used = new Set();
      for (const m of page.text.matchAll(/<img\b[^>]*>/gi)) {
        for (const attr of ['alt', 'width', 'height']) if (!new RegExp(`\\b${attr}="`).test(m[0])) report(this, page, lineOf(page, m.index), `<img> sem ${attr}`);
        const src = m[0].match(/src="\/landing\/([^"]+)"/)?.[1];
        if (src) used.add(src);
      }
      const folder = join(root, 'public/landing');
      for (const name of used) if (!existsSync(join(folder, name))) report(this, page, 0, `imagem em falta: public/landing/${name}`);
      for (const name of existsSync(folder) ? readdirSync(folder) : []) if (!used.has(name)) report(this, page, 0, `imagem sem uso: public/landing/${name}`);
    },
  },
  {
    id: 'LAND-05', spec: ARQ, title: 'Código da página pública em inglês (classes, ids, atributos, nomes); textos visíveis em português',
    check({ root, files, report }) {
      const page = rootFile(root, 'index.html');
      for (const m of page.text.matchAll(/\b(class|id|data-[\w-]+)="([^"]*)"/g)) {
        if (m[1].startsWith('data-') && m[1] !== 'data-phrases') report(this, page, lineOf(page, m.index), `atributo não previsto: ${m[1]}`);
        if (m[1] === 'data-phrases') continue; // value is visible text
        if (/[^\x20-\x7e]/.test(m[2]) || PORTUGUESE_NAMES.test(m[2])) report(this, page, lineOf(page, m.index), `${m[1]} em português ou com acentos: "${m[2].slice(0, 60)}"`);
      }
      const code = [...files.filter((x) => x.rel.startsWith('landing/')), ...LANDING_SOURCES.map((rel) => rootFile(root, rel))];
      for (const f of code) {
        for (const m of f.text.matchAll(/\b(?:const|let|function|class)\s+([A-Za-z_$][\w$]*)/g)) {
          if (PORTUGUESE_NAMES.test(m[1])) report(this, f, lineOf(f, m.index), `nome em português: ${m[1]}`);
        }
      }
      const css = rootFile(root, 'src/landing/landing.css');
      for (const m of css.text.matchAll(/(?:^|[\s,}])\.([a-z][\w-]*)|@keyframes\s+([\w-]+)/gm)) {
        const name = m[1] ?? m[2];
        if (PORTUGUESE_NAMES.test(name.replace(/-/g, ' '))) report(this, css, lineOf(css, m.index), `classe ou animação em português: ${name}`);
      }
    },
  },
];
