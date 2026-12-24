/**
 * Writes web/index.html from web/landing (docs/WEB_ARCHITECTURE_SPEC.md §6).
 *   npm run landing
 * The harness rule LAND-01 fails while the committed index.html differs from this output.
 */
import { writeFileSync } from 'node:fs';
import { CONTENT } from '../landing/content.mjs';
import { render } from '../landing/render.mjs';

const target = new URL('../index.html', import.meta.url);
writeFileSync(target, render(CONTENT));
console.log('index.html actualizado a partir de landing/content.mjs');
