// Cards and text blocks appear as the page is scrolled: each `.reveal` element, and each child of a `.reveal-group`,
// fades in when it enters the screen. Cards entering together follow one another.
// Without this script (or with reduced motion) everything is simply visible.

/** Delay between cards that enter the screen at the same moment. */
const STAGGER_MS = 110
/** The element must be this far inside the bottom edge before it appears. */
const ROOT_MARGIN = '0px 0px -8% 0px'

export function startReveal() {
  // Only what is still below the screen waits: content already on show (page reopened halfway) never blinks.
  const waiting = [...document.querySelectorAll<HTMLElement>('.reveal, .reveal-group > *')]
    .filter((element) => element.getBoundingClientRect().top >= window.innerHeight)

  const observer = new IntersectionObserver((entries) => {
    entries.filter((entry) => entry.isIntersecting).forEach((entry, order) => {
      const element = entry.target as HTMLElement
      observer.unobserve(element)
      element.style.setProperty('--reveal-delay', `${order * STAGGER_MS}ms`)
      element.classList.replace('reveal-armed', 'reveal-live')
    })
  }, { rootMargin: ROOT_MARGIN })

  for (const element of waiting) {
    element.classList.add('reveal-armed')
    observer.observe(element)
  }
}
