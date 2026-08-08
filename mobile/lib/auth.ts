import * as SecureStore from 'expo-secure-store';

export const AUTH_TOKEN_KEY = 'autojobapply.supabase.jwt';

export type TokenListener = (token: string | null) => void;

const listeners = new Set<TokenListener>();

export function subscribeToken(listener: TokenListener): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

function notify(token: string | null): void {
  listeners.forEach((listener) => {
    try {
      listener(token);
    } catch {
      // ignore listener errors
    }
  });
}

export async function getToken(): Promise<string | null> {
  try {
    return await SecureStore.getItemAsync(AUTH_TOKEN_KEY);
  } catch {
    return null;
  }
}

export async function setToken(token: string): Promise<void> {
  const trimmed = token.trim();
  if (!trimmed) {
    throw new Error('Token cannot be empty');
  }
  await SecureStore.setItemAsync(AUTH_TOKEN_KEY, trimmed);
  notify(trimmed);
}

export async function clearToken(): Promise<void> {
  try {
    await SecureStore.deleteItemAsync(AUTH_TOKEN_KEY);
  } catch {
    // ignore delete failures
  }
  notify(null);
}

export async function hasToken(): Promise<boolean> {
  const token = await getToken();
  return Boolean(token);
}
