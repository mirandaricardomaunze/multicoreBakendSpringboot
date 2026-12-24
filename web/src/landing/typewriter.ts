// Hero typewriter: types and deletes the phrases listed in data-phrases ("a|b|c").
// The element already holds the first phrase, so the page reads correctly without this script.

const TYPE_MS = 75
const DELETE_MS = 35
const HOLD_MS = 2200
const GAP_MS = 350
const START_MS = 2600

export function startTypewriter(target: HTMLElement, cursor: HTMLElement | null) {
  const phrases = (target.dataset.phrases ?? '').split('|').filter(Boolean)
  if (phrases.length < 2) return
  cursor?.classList.add('cursor-active')
  let index = 0
  let length = phrases[0].length
  let deleting = true

  const step = () => {
    const phrase = phrases[index]
    if (deleting) {
      length -= 1
      target.textContent = phrase.slice(0, length)
      if (length > 0) return window.setTimeout(step, DELETE_MS)
      deleting = false
      index = (index + 1) % phrases.length
      return window.setTimeout(step, GAP_MS)
    }
    length += 1
    target.textContent = phrase.slice(0, length)
    if (length < phrase.length) return window.setTimeout(step, TYPE_MS)
    deleting = true
    return window.setTimeout(step, HOLD_MS)
  }
  window.setTimeout(step, START_MS)
}
