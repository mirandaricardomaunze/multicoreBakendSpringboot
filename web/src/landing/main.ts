// Public page entry point (docs/WEB_ARCHITECTURE_SPEC.md §6): wires the page behaviour to its elements.
// Decoupled from the application: imports only files in src/landing, no dependencies, no network requests.
import { startScrollButtons } from './scrollButtons'
import { startTypewriter } from './typewriter'

const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches

const phrases = document.querySelector<HTMLElement>('[data-phrases]')
if (phrases && !reducedMotion) startTypewriter(phrases, phrases.nextElementSibling as HTMLElement | null)

const up = document.getElementById('scroll-up')
const down = document.getElementById('scroll-down')
if (up && down) startScrollButtons(up, down, reducedMotion ? 'auto' : 'smooth')
