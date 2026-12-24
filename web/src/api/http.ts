/**
 * Cliente HTTP da web — equivalente ao `DesktopApiClient` do desktop Swing.
 *
 * Mesmo contrato com o backend:
 *  - `Authorization: Bearer <token>` e `X-Company-Id: <empresa activa>` em todos os pedidos autenticados;
 *  - erros lidos do campo `message` do JSON do backend;
 *  - 401 com sessão → sessão terminada (volta ao login);
 *  - 426 → versão de cliente recusada;
 *  - avisos de operação no cabeçalho `X-Operation-Warning` (URL-encoded) mostrados como toast.
 *
 * A web NÃO envia `X-Client-Version` (o backend deixa passar clientes sem o cabeçalho).
 */
import { useSession } from '@/auth/session';
import { beginRequest } from './activity';

export const UNREACHABLE_MESSAGE =
  'Não foi possível ligar ao servidor. Verifique a ligação à internet e tente novamente.';
export const SESSION_EXPIRED_MESSAGE = 'A sessão terminou. Entre novamente para continuar.';
const DEFAULT_ERROR = 'O servidor recusou o pedido.';

/** Tempo máximo à espera da resposta do servidor. */
export const REQUEST_TIMEOUT_MS = 30_000;
/** Operações que demoram por natureza: cópias de segurança, SAF-T, assistente, envio de email, ficheiros. */
export const LONG_REQUEST_TIMEOUT_MS = 180_000;
const LONG_PATHS = [/^\/api\/backup\//, /^\/api\/fiscal\/saft\//, /^\/api\/intelligence\//, /^\/api\/print\//, /\/email(\/|$)/, /^\/api\/platform\/.*backup/, /^\/api\/monitoring\/test-/];

/** 408: não há repetição automática (como nos outros 4xx), para não deixar o utilizador à espera várias vezes. */
export const TIMEOUT_STATUS = 408;
export const TIMEOUT_READ_MESSAGE = 'Sem resposta do servidor. Verifique a ligação à internet e tente novamente.';
export const TIMEOUT_WRITE_MESSAGE =
  'Sem resposta do servidor. A operação pode ter sido registada: confirme na lista antes de a repetir.';

const BASE_URL = (import.meta.env.VITE_API_BASE_URL as string | undefined)?.replace(/\/$/, '') ?? '';

export class ApiError extends Error {
  readonly status: number;
  readonly body: unknown;
  constructor(status: number, message: string, body?: unknown) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.body = body;
  }
}

type Query = Record<string, string | number | boolean | null | undefined | Array<string | number>>;

export interface RequestOptions {
  query?: Query;
  body?: unknown;
  /** Corpo binário (ex.: imagem ou CSV) enviado como application/octet-stream. */
  raw?: Blob | ArrayBuffer | Uint8Array;
  headers?: Record<string, string>;
  /** Ignora o token (usado no próprio login). */
  anonymous?: boolean;
  /** Token alternativo (sessão restrita durante troca de password / configuração 2FA). */
  token?: string;
  signal?: AbortSignal;
  /** Tempo máximo à espera da resposta, em milissegundos. Por omissão 30 s (180 s nas operações longas e ficheiros). */
  timeoutMs?: number;
}

function timeoutFor(path: string, opts: RequestOptions, accept: string): number {
  if (opts.timeoutMs !== undefined) return opts.timeoutMs;
  if (opts.raw !== undefined || accept !== 'application/json' || LONG_PATHS.some((re) => re.test(path))) return LONG_REQUEST_TIMEOUT_MS;
  return REQUEST_TIMEOUT_MS;
}

type WarningListener = (message: string) => void;
let warningListener: WarningListener | null = null;
export function onOperationWarning(listener: WarningListener | null) {
  warningListener = listener;
}

export function buildUrl(path: string, query?: Query): string {
  const p = path.startsWith('/') ? path : `/${path}`;
  const qs = new URLSearchParams();
  if (query) {
    for (const [k, v] of Object.entries(query)) {
      if (v === undefined || v === null || v === '') continue;
      if (Array.isArray(v)) v.forEach((x) => qs.append(k, String(x)));
      else qs.append(k, String(v));
    }
  }
  const s = qs.toString();
  return `${BASE_URL}${p}${s ? `?${s}` : ''}`;
}

function headersFor(opts: RequestOptions, accept: string): Headers {
  // Pedidos binários (PDF, CSV, XML) também aceitam JSON: sem isto o servidor não consegue enviar a mensagem
  // de erro ("documento não encontrado", "sem permissão") e responde 500 sem corpo.
  const acceptHeader = accept === 'application/json' ? accept : `${accept}, application/json;q=0.9`;
  const h = new Headers({ Accept: acceptHeader, ...(opts.headers ?? {}) });
  if (!opts.anonymous) {
    const { token, activeCompanyId } = useSession.getState();
    const t = opts.token ?? token;
    if (t) {
      h.set('Authorization', `Bearer ${t}`);
      if (activeCompanyId != null && !opts.token) h.set('X-Company-Id', String(activeCompanyId));
    }
  }
  return h;
}

async function errorMessage(res: Response): Promise<{ message: string; body: unknown }> {
  const text = await res.text().catch(() => '');
  try {
    const json = JSON.parse(text);
    if (json && typeof json.message === 'string' && json.message.trim()) return { message: json.message, body: json };
    if (json && Array.isArray(json.errors) && json.errors.length) {
      return { message: json.errors.map((e: unknown) => (typeof e === 'string' ? e : (e as { message?: string }).message)).join('\n'), body: json };
    }
    return { message: DEFAULT_ERROR, body: json };
  } catch {
    return { message: DEFAULT_ERROR, body: text };
  }
}

function relayWarnings(res: Response) {
  const v = res.headers.get('X-Operation-Warning');
  if (!v || !warningListener) return;
  v.split(',').forEach((part) => {
    try {
      const msg = decodeURIComponent(part.trim().replace(/\+/g, ' '));
      if (msg) warningListener?.(msg);
    } catch {
      /* cabeçalho mal formado: ignorar */
    }
  });
}

/**
 * Faz o pedido e lê a resposta com `read`, com tempo limite e registo no indicador global de actividade.
 * O tempo limite cobre a espera e a leitura da resposta; o `signal` de quem chama continua a cancelar o pedido.
 */
async function request<T>(method: string, path: string, opts: RequestOptions, read: (res: Response) => Promise<T>, accept = 'application/json'): Promise<T> {
  const end = beginRequest();
  const controller = new AbortController();
  let timedOut = false;
  const timer = setTimeout(() => { timedOut = true; controller.abort(); }, timeoutFor(path, opts, accept));
  const outer = opts.signal;
  const forward = () => controller.abort();
  if (outer) {
    if (outer.aborted) controller.abort();
    else outer.addEventListener('abort', forward, { once: true });
  }
  try {
    return await read(await send(method, path, { ...opts, signal: controller.signal }, accept));
  } catch (e) {
    if (timedOut && (e as Error).name === 'AbortError') {
      throw new ApiError(TIMEOUT_STATUS, method === 'GET' ? TIMEOUT_READ_MESSAGE : TIMEOUT_WRITE_MESSAGE);
    }
    throw e;
  } finally {
    clearTimeout(timer);
    outer?.removeEventListener('abort', forward);
    end();
  }
}

async function send(method: string, path: string, opts: RequestOptions, accept = 'application/json'): Promise<Response> {
  const headers = headersFor(opts, accept);
  let body: BodyInit | undefined;
  if (opts.raw !== undefined) {
    headers.set('Content-Type', 'application/octet-stream');
    body = opts.raw as BodyInit;
  } else if (opts.body !== undefined) {
    headers.set('Content-Type', 'application/json');
    body = JSON.stringify(opts.body);
  }
  let res: Response;
  try {
    res = await fetch(buildUrl(path, opts.query), { method, headers, body, signal: opts.signal });
  } catch (e) {
    if ((e as Error).name === 'AbortError') throw e;
    throw new ApiError(0, UNREACHABLE_MESSAGE);
  }
  if (res.status === 401) {
    const { message, body: errBody } = await errorMessage(res);
    const hadSession = !opts.anonymous && !!useSession.getState().token && !opts.token;
    if (hadSession) {
      useSession.getState().expire();
      throw new ApiError(401, SESSION_EXPIRED_MESSAGE, errBody);
    }
    throw new ApiError(401, message, errBody);
  }
  if (res.status === 426) {
    const { message, body: errBody } = await errorMessage(res);
    throw new ApiError(426, message === DEFAULT_ERROR ? 'Esta versão do cliente já não é aceite pelo servidor.' : message, errBody);
  }
  if (!res.ok) {
    const { message, body: errBody } = await errorMessage(res);
    throw new ApiError(res.status, message, errBody);
  }
  relayWarnings(res);
  return res;
}

async function json<T>(res: Response): Promise<T> {
  if (res.status === 204) return undefined as T;
  const text = await res.text();
  if (!text) return undefined as T;
  try {
    return JSON.parse(text) as T;
  } catch {
    // alguns endpoints devolvem texto simples
    return text as unknown as T;
  }
}

/** API tipada — espelha os métodos de `DesktopApiClient`. */
export const http = {
  get: <T>(path: string, opts: RequestOptions = {}) => request('GET', path, opts, (r) => json<T>(r)),
  post: <T = void>(path: string, body?: unknown, opts: RequestOptions = {}) =>
    request('POST', path, { ...opts, body: body === undefined ? opts.body : body }, (r) => json<T>(r)),
  put: <T = void>(path: string, body?: unknown, opts: RequestOptions = {}) =>
    request('PUT', path, { ...opts, body }, (r) => json<T>(r)),
  patch: <T = void>(path: string, body?: unknown, opts: RequestOptions = {}) =>
    request('PATCH', path, { ...opts, body }, (r) => json<T>(r)),
  delete: <T = void>(path: string, opts: RequestOptions = {}) => request('DELETE', path, opts, (r) => json<T>(r)),
  /** POST de bytes crus (imagem, CSV, extracto bancário). */
  postBytes: <T = void>(path: string, raw: Blob | ArrayBuffer | Uint8Array, opts: RequestOptions = {}) =>
    request('POST', path, { ...opts, raw }, (r) => json<T>(r)),
  /** GET binário — PDFs de /api/print/**, CSV, XML SAF-T, backups. */
  getBlob: (path: string, accept = 'application/pdf', opts: RequestOptions = {}) =>
    request('GET', path, opts, (r) => r.blob(), accept),
  /** POST que devolve binário (ex.: PDF gerado a partir de um corpo). */
  postForBlob: (path: string, body?: unknown, accept = 'application/pdf', opts: RequestOptions = {}) =>
    request('POST', path, { ...opts, body }, (r) => r.blob(), accept),
};

/** Abre um PDF/binário num novo separador (equivalente a "Imprimir/Pré-visualizar" do desktop). */
export async function openBlob(blobPromise: Promise<Blob>) {
  const w = window.open('', '_blank');
  try {
    const blob = await blobPromise;
    const url = URL.createObjectURL(blob);
    if (w) w.location.href = url;
    else window.open(url, '_blank');
    setTimeout(() => URL.revokeObjectURL(url), 60_000);
  } catch (e) {
    w?.close();
    throw e;
  }
}

/** Descarrega um binário com o nome indicado (CSV, XML, Excel, backup). */
export async function downloadBlob(blobPromise: Promise<Blob>, filename: string) {
  const blob = await blobPromise;
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 10_000);
}

export function errorText(e: unknown): string {
  if (e instanceof ApiError) return e.message;
  if (e instanceof Error) return e.message;
  return DEFAULT_ERROR;
}
