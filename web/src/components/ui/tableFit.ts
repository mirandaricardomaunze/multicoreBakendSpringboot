import { useLayoutEffect, useRef, useState } from 'react';

/**
 * Secondary columns (`wideOnly`) show only when the whole table fits its card (spec §5): the table measures itself,
 * so the result follows the real room left by the side menu, not a fixed screen width. When the columns are hidden,
 * the width they needed is kept and they come back once the card is that wide again.
 */
export function useWideColumnsFit(hasWide: boolean) {
  const box = useRef<HTMLDivElement>(null);
  const [fits, setFits] = useState(true);
  const needed = useRef(0);

  useLayoutEffect(() => {
    const el = box.current;
    if (!el || !hasWide) return;
    const check = () => {
      const table = el.querySelector('table');
      const room = el.clientWidth;
      if (!table || room === 0) return; // below md the table is not drawn (cards instead)
      if (fits && table.scrollWidth > room + 1) {
        needed.current = table.scrollWidth;
        setFits(false);
      } else if (!fits && room >= needed.current) {
        setFits(true);
      }
    };
    check();
    const observer = new ResizeObserver(check);
    observer.observe(el);
    const table = el.querySelector('table');
    if (table) observer.observe(table);
    return () => observer.disconnect();
  }, [hasWide, fits]);

  return { box, wideClass: fits ? undefined : 'hidden' };
}
