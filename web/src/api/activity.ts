/**
 * Pedidos ao servidor em curso, para o indicador global (barra no topo e aviso de demora).
 * O cliente HTTP regista o início e o fim de cada pedido; o componente `RequestActivityBar` lê este estado.
 */
import { useSyncExternalStore } from 'react';

export interface RequestActivity {
  /** Quantos pedidos estão em curso. */
  pending: number;
  /** Início (Date.now()) do pedido em curso mais antigo, ou null sem pedidos. */
  oldestStartedAt: number | null;
}

const started = new Map<number, number>();
let nextId = 1;
let snapshot: RequestActivity = { pending: 0, oldestStartedAt: null };
const listeners = new Set<() => void>();

function publish() {
  let oldest: number | null = null;
  started.forEach((at) => { if (oldest === null || at < oldest) oldest = at; });
  snapshot = { pending: started.size, oldestStartedAt: oldest };
  listeners.forEach((l) => l());
}

/** Regista um pedido; devolve a função que o dá por terminado (pode ser chamada mais de uma vez). */
export function beginRequest(): () => void {
  const id = nextId++;
  started.set(id, Date.now());
  publish();
  return () => { if (started.delete(id)) publish(); };
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => { listeners.delete(listener); };
}

export function getRequestActivity(): RequestActivity {
  return snapshot;
}

export function useRequestActivity(): RequestActivity {
  return useSyncExternalStore(subscribe, getRequestActivity, getRequestActivity);
}
