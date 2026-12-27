import { useLayoutEffect, useRef, useState } from 'react';

/**
 * The table measures itself against its card (spec §5), so the result follows the real room left by the side menu,
 * not a fixed screen width. Three steps: all columns → secondary columns (`wideOnly`) hidden → the card list used on
 * the phone, so no column is ever off screen (tablet, small window). The width each step needed is kept, and the
 * table comes back once the card is that wide again.
 */
type Step = 0 | 1 | 2; // 0 = all columns, 1 = wideOnly hidden, 2 = card list

export function useWideColumnsFit(hasWide: boolean) {
  const box = useRef<HTMLDivElement>(null);
  const [step, setStep] = useState<Step>(0);
  const needed = useRef<[number, number]>([0, 0]); // width the table needed at step 0 and at step 1

  useLayoutEffect(() => {
    const el = box.current;
    if (!el) return;
    const check = () => {
      const room = el.clientWidth;
      if (room === 0) return; // below md the table is not drawn (cards instead)
      if (step === 0 || step === 1) {
        const table = el.querySelector('table');
        if (!table) return;
        if (table.scrollWidth > room + 1) {
          needed.current[step] = table.scrollWidth;
          setStep(step === 0 && hasWide ? 1 : 2);
          return;
        }
      }
      if (step > 0) {
        const target: 0 | 1 = step === 2 && hasWide ? 1 : 0;
        if (room >= needed.current[target]) setStep(target);
      }
    };
    check();
    const observer = new ResizeObserver(check);
    observer.observe(el);
    const table = el.querySelector('table');
    if (table) observer.observe(table);
    return () => observer.disconnect();
  }, [hasWide, step]);

  return { box, wideClass: step >= 1 ? 'hidden' : undefined, cards: step === 2 };
}
