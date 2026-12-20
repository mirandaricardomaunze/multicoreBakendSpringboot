/**
 * Estado lido/por ler das notificações — NotificationReadStore do desktop.
 * As notificações são derivadas (sem id): a chave combina os campos visíveis. Guardado em localStorage
 * (no desktop: Preferences do utilizador), com o máximo de 200 chaves.
 */
import { useCallback, useSyncExternalStore } from 'react';
import type { NotificationItem } from './feed';

const STORAGE_KEY = 'multicore-web-notifications-read';
const MAX_KEYS = 200;

export const keyOf = (i: NotificationItem) => `${i.type}|${i.title}|${i.detail}|${i.when}`;

function load(): string[] {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    const v = raw ? JSON.parse(raw) : [];
    return Array.isArray(v) ? v.filter((x) => typeof x === 'string') : [];
  } catch {
    return [];
  }
}

let keys: string[] = load();
let snapshot = new Set(keys);
const listeners = new Set<() => void>();

function save() {
  if (keys.length > MAX_KEYS) keys = keys.slice(keys.length - MAX_KEYS);
  snapshot = new Set(keys);
  try { localStorage.setItem(STORAGE_KEY, JSON.stringify(keys)); } catch { /* sem persistência: continua em memória */ }
  listeners.forEach((l) => l());
}

function addKeys(items: NotificationItem[]) {
  let changed = false;
  for (const item of items) {
    const k = keyOf(item);
    if (!snapshot.has(k)) { keys.push(k); snapshot.add(k); changed = true; }
  }
  if (changed) save();
}

const subscribe = (l: () => void) => {
  listeners.add(l);
  const onStorage = (e: StorageEvent) => { if (e.key === STORAGE_KEY) { keys = load(); snapshot = new Set(keys); l(); } };
  window.addEventListener('storage', onStorage);
  return () => { listeners.delete(l); window.removeEventListener('storage', onStorage); };
};

export function useReadStore() {
  const read = useSyncExternalStore(subscribe, () => snapshot);
  const isRead = useCallback((i: NotificationItem) => read.has(keyOf(i)), [read]);
  return {
    isRead,
    markRead: (i: NotificationItem) => addKeys([i]),
    markAllRead: (items: NotificationItem[]) => addKeys(items),
    unreadCount: (items: NotificationItem[]) => items.filter((i) => !read.has(keyOf(i))).length,
  };
}
