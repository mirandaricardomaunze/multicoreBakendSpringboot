// Testimonial slides: previous/next buttons, one dot per slide and slow automatic advance.
// The track is a plain sideways scroller, so swiping works by itself and every slide is reachable without this script.

const AUTO_MS = 7000

export function startTestimonials(root: HTMLElement, reducedMotion: boolean) {
  const track = root.querySelector<HTMLElement>('.slides')
  const controls = root.querySelector<HTMLElement>('.slide-controls')
  if (!track || !controls || track.children.length < 2) return
  const count = track.children.length
  const dots = [...controls.querySelectorAll<HTMLElement>('.slide-dot')]
  const behavior: ScrollBehavior = reducedMotion ? 'auto' : 'smooth'

  const current = () => Math.round(track.scrollLeft / track.clientWidth)
  const show = (index: number) => track.scrollTo({ left: ((index + count) % count) * track.clientWidth, behavior })
  const refresh = () => dots.forEach((dot, index) => dot.setAttribute('aria-current', String(index === current())))

  // Once the visitor takes control the slides stop moving by themselves.
  let timer = 0
  const stop = () => window.clearInterval(timer)
  const choose = (index: number) => { stop(); show(index) }
  controls.querySelector('.slide-previous')?.addEventListener('click', () => choose(current() - 1))
  controls.querySelector('.slide-next')?.addEventListener('click', () => choose(current() + 1))
  dots.forEach((dot, index) => dot.addEventListener('click', () => choose(index)))
  track.addEventListener('pointerdown', stop, { passive: true })
  track.addEventListener('wheel', stop, { passive: true })
  track.addEventListener('keydown', stop)
  track.addEventListener('scroll', refresh, { passive: true })

  controls.hidden = false
  refresh()
  if (reducedMotion) return
  timer = window.setInterval(() => {
    if (!root.matches(':hover, :focus-within')) show(current() + 1)
  }, AUTO_MS)
}
