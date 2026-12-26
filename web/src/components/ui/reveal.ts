import { useEffect, useRef } from 'react';

/**
 * Master-detail grid (table + record side by side only on wide screens): below that width the detail sits under the
 * table, so choosing a row scrolls the detail into view when it starts below the visible area (UI-11). Put the
 * returned ref on the grid; its last child is the detail.
 */
export function useRevealDetail<T extends HTMLElement = HTMLDivElement>(selectedKey: unknown) {
  const grid = useRef<T>(null);
  useEffect(() => {
    if (selectedKey == null) return;
    const detail = grid.current?.lastElementChild as HTMLElement | null | undefined;
    if (!detail) return;
    // Wait a frame so the detail of the new row is rendered before measuring it.
    const frame = requestAnimationFrame(() => {
      if (detail.getBoundingClientRect().top > window.innerHeight - 120) detail.scrollIntoView({ behavior: 'smooth', block: 'start' });
    });
    return () => cancelAnimationFrame(frame);
  }, [selectedKey]);
  return grid;
}
