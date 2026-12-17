const TOKEN_KEY = "smart-fridge-token";

export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
  ) {
    super(message);
  }
}

export const token = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (value: string) => localStorage.setItem(TOKEN_KEY, value),
  clear: () => localStorage.removeItem(TOKEN_KEY),
};

let onExpired = () => {};

/** Извиква се, когато сървърът вече не приема токена. */
export function setSessionExpiredHandler(handler: () => void) {
  onExpired = handler;
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = {};
  const current = token.get();
  if (current && !path.startsWith("/auth/")) headers.Authorization = `Bearer ${current}`;
  if (body !== undefined) headers["Content-Type"] = "application/json";

  let response: Response;
  try {
    response = await fetch(`/api${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError(0, "Няма връзка със сървъра. Проверете дали е пуснат и опитайте пак.");
  }

  const text = await response.text();
  if (!response.ok) {
    if (response.status === 401 && !path.startsWith("/auth/")) onExpired();
    throw new ApiError(response.status, messageFrom(text) ?? `Сървърът върна грешка ${response.status}. Опитайте пак.`);
  }
  return (text ? JSON.parse(text) : undefined) as T;
}

function messageFrom(text: string): string | undefined {
  try {
    const message = (JSON.parse(text) as { message?: unknown }).message;
    return typeof message === "string" && message ? message : undefined;
  } catch {
    return undefined;
  }
}

export const api = {
  get: <T>(path: string) => request<T>("GET", path),
  post: <T = void>(path: string, body?: unknown) => request<T>("POST", path, body),
  put: <T = void>(path: string, body?: unknown) => request<T>("PUT", path, body),
  delete: <T = void>(path: string) => request<T>("DELETE", path),
};

/** Номер на едно намерение на потребителя. Сървърът изпълнява всеки номер най-много веднъж. */
export function newRequestId(): string {
  // randomUUID липсва, когато страницата е отворена през http от друг компютър.
  return crypto.randomUUID?.() ?? Array.from(crypto.getRandomValues(new Uint8Array(16)), (byte) => byte.toString(16).padStart(2, "0")).join("");
}
