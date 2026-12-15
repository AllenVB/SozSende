import { apiBaseUrl } from './config';

/** RFC 9457 problem body returned by the API. */
export type Problem = {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  code?: string;
};

export class ApiError extends Error {
  readonly status: number;
  readonly problem: Problem | undefined;

  constructor(status: number, problem: Problem | undefined) {
    super(problem?.title ?? `HTTP ${status}`);
    this.name = 'ApiError';
    this.status = status;
    this.problem = problem;
  }
}

export class NetworkError extends Error {
  constructor(cause: unknown) {
    super('network');
    this.name = 'NetworkError';
    this.cause = cause;
  }
}

type AuthHooks = {
  getAccessToken: () => Promise<string | null>;
  refresh: () => Promise<boolean>;
};

let authHooks: AuthHooks | null = null;

/** Registered by the session store so the client stays free of state imports. */
export function configureAuth(hooks: AuthHooks | null): void {
  authHooks = hooks;
}

export type RequestOptions = {
  method?: 'GET' | 'POST' | 'PATCH' | 'PUT' | 'DELETE';
  body?: unknown;
  auth?: boolean;
  signal?: AbortSignal;
};

async function send(path: string, options: RequestOptions, token: string | null): Promise<Response> {
  const headers: Record<string, string> = { Accept: 'application/json' };
  if (options.body !== undefined) headers['Content-Type'] = 'application/json';
  if (token) headers.Authorization = `Bearer ${token}`;
  try {
    return await fetch(`${apiBaseUrl()}${path}`, {
      method: options.method ?? 'GET',
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
      signal: options.signal,
    });
  } catch (e) {
    throw new NetworkError(e);
  }
}

async function parseProblem(res: Response): Promise<Problem | undefined> {
  try {
    const text = await res.text();
    return text.length === 0 ? undefined : (JSON.parse(text) as Problem);
  } catch {
    return undefined;
  }
}

export async function apiFetch<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const useAuth = options.auth ?? true;
  let token = useAuth && authHooks ? await authHooks.getAccessToken() : null;
  let res = await send(path, options, token);

  if (res.status === 401 && useAuth && authHooks && (await authHooks.refresh())) {
    token = await authHooks.getAccessToken();
    res = await send(path, options, token);
  }
  if (!res.ok) {
    throw new ApiError(res.status, await parseProblem(res));
  }
  // 202/204 and other success replies may carry no body.
  const text = await res.text();
  return (text.length === 0 ? undefined : JSON.parse(text)) as T;
}
