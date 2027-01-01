// Attention effects on the public page: compact top bar after the hero, hero light following the pointer,
// and the "one sale, everything updated" sequence played once when it scrolls into view.
// Each effect is optional: without this script the page shows the same content, fully lit and static.

/** Part of the target list that must be visible before the sequence plays (the section is taller than a phone). */
const FLOW_THRESHOLD = 0.4

export function startStickyBar(bar: HTMLElement, hero: HTMLElement) {
  bar.classList.add('bar-hidden')
  bar.hidden = false
  new IntersectionObserver(([entry]) => bar.classList.toggle('bar-hidden', entry.isIntersecting)).observe(hero)
}

export function startHeroGlow(glow: HTMLElement, hero: HTMLElement) {
  if (!window.matchMedia('(pointer: fine)').matches) return
  hero.addEventListener('pointermove', (event) => {
    const box = hero.getBoundingClientRect()
    glow.style.setProperty('--x', `${event.clientX - box.left}px`)
    glow.style.setProperty('--y', `${event.clientY - box.top}px`)
  }, { passive: true })
}

export function startFlow(section: HTMLElement) {
  section.classList.add('flow-armed')
  const observer = new IntersectionObserver(([entry]) => {
    if (!entry.isIntersecting) return
    section.classList.replace('flow-armed', 'flow-live')
    observer.disconnect()
  }, { threshold: FLOW_THRESHOLD })
  observer.observe(section.querySelector('ol') ?? section)
}
