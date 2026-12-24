// Floating up/down buttons: up goes to the top, down to the next block (header, sections, footer).
// They start hidden in the HTML and only appear when this script runs.

/** A block counts as "next" when its top is below this offset (sections have a 24px scroll margin). */
const NEXT_OFFSET_PX = 40
const TOP_ZONE_PX = 300
const BOTTOM_SLACK_PX = 8

export function startScrollButtons(up: HTMLElement, down: HTMLElement, behavior: ScrollBehavior) {
  const blocks = () => [...document.querySelectorAll<HTMLElement>('header, main > section, footer')]

  up.addEventListener('click', () => window.scrollTo({ top: 0, behavior }))
  down.addEventListener('click', () => {
    blocks().find((block) => block.getBoundingClientRect().top > NEXT_OFFSET_PX)?.scrollIntoView({ behavior })
  })

  const refresh = () => {
    const atTop = window.scrollY < TOP_ZONE_PX
    const atBottom = window.innerHeight + window.scrollY >= document.documentElement.scrollHeight - BOTTOM_SLACK_PX
    up.classList.toggle('floating-hidden', atTop)
    down.classList.toggle('floating-hidden', atBottom)
  }
  up.hidden = false
  down.hidden = false
  refresh()
  window.addEventListener('scroll', refresh, { passive: true })
  window.addEventListener('resize', refresh, { passive: true })
}
