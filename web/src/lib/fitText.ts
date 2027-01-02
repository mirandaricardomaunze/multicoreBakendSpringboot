/**
 * Font size that keeps a value on one line: it shrinks with its container (the nearest ancestor with
 * `[container-type:inline-size]`), from `max` down to 12 px. Short values keep their normal size.
 */
export function fitText(text: unknown, max: string): { fontSize: string } | undefined {
  const n = typeof text === 'string' ? text.length : 0;
  return n < 8 ? undefined : { fontSize: `clamp(0.75rem, ${(190 / n).toFixed(1)}cqw, ${max})` };
}
