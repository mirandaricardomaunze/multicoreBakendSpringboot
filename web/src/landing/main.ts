// Public page entry point (docs/WEB_ARCHITECTURE_SPEC.md §6): wires the page behaviour to its elements.
// Decoupled from the application: imports only files in src/landing, no dependencies, no network requests.
import { startFlow, startHeroGlow, startStickyBar } from './attention'
import { startReveal } from './reveal'
import { startScrollButtons } from './scrollButtons'
import { startTestimonials } from './testimonials'
import { startTypewriter } from './typewriter'

const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches

const phrases = document.querySelector<HTMLElement>('[data-phrases]')
if (phrases && !reducedMotion) startTypewriter(phrases, phrases.nextElementSibling as HTMLElement | null)

const up = document.getElementById('scroll-up')
const down = document.getElementById('scroll-down')
if (up && down) startScrollButtons(up, down, reducedMotion ? 'auto' : 'smooth')

const hero = document.querySelector<HTMLElement>('header')
const bar = document.getElementById('sticky-bar')
if (hero && bar) startStickyBar(bar, hero)

const glow = document.getElementById('hero-glow')
if (hero && glow && !reducedMotion) startHeroGlow(glow, hero)

const flow = document.getElementById('como-funciona')
if (flow && !reducedMotion) startFlow(flow)

const testimonials = document.getElementById('depoimentos')
if (testimonials) startTestimonials(testimonials, reducedMotion)

if (!reducedMotion) startReveal()
