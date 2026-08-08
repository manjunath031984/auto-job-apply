import { router } from 'expo-router';
import {
  createContext,
  ReactNode,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from 'react';
import { api, UnauthorizedError } from './api';
import { clearToken, getToken, setToken, subscribeToken } from './auth';
import type { MeResponse } from './types';
import { toUserFacingError } from './network';

type AuthContextValue = {
  token: string | null;
  user: MeResponse | null;
  loading: boolean;
  signIn: (jwt: string) => Promise<void>;
  signOut: () => Promise<void>;
  refreshUser: () => Promise<void>;
};

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [token, setTokenState] = useState<string | null>(null);
  const [user, setUser] = useState<MeResponse | null>(null);
  const [loading, setLoading] = useState(true);

  const refreshUser = useCallback(async () => {
    const current = await getToken();
    if (!current) {
      setTokenState(null);
      setUser(null);
      return;
    }
    try {
      const me = await api.me();
      setTokenState(current);
      setUser(me);
    } catch (error) {
      if (error instanceof UnauthorizedError) {
        setTokenState(null);
        setUser(null);
        return;
      }
      // Keep token on transient network errors; user can still retry.
      setTokenState(current);
      throw error;
    }
  }, []);

  useEffect(() => {
    let mounted = true;
    (async () => {
      try {
        const stored = await getToken();
        if (!mounted) return;
        if (!stored) {
          setLoading(false);
          return;
        }
        setTokenState(stored);
        try {
          const me = await api.me();
          if (mounted) setUser(me);
        } catch (error) {
          if (error instanceof UnauthorizedError) {
            if (mounted) {
              setTokenState(null);
              setUser(null);
            }
          }
        }
      } finally {
        if (mounted) setLoading(false);
      }
    })();

    const unsubscribe = subscribeToken((next) => {
      setTokenState(next);
      if (!next) {
        setUser(null);
      }
    });

    return () => {
      mounted = false;
      unsubscribe();
    };
  }, []);

  const signIn = useCallback(async (jwt: string) => {
    const trimmed = jwt.trim();
    if (!trimmed) {
      throw new Error('Paste a Supabase access token to continue.');
    }
    try {
      const me = await api.me(trimmed);
      await setToken(trimmed);
      setUser(me);
      setTokenState(trimmed);
    } catch (error) {
      if (error instanceof UnauthorizedError) {
        throw new Error('Invalid or expired token.');
      }
      throw new Error(toUserFacingError(error));
    }
  }, []);

  const signOut = useCallback(async () => {
    await clearToken();
    setUser(null);
    setTokenState(null);
    router.replace('/login');
  }, []);

  const value = useMemo(
    () => ({ token, user, loading, signIn, signOut, refreshUser }),
    [token, user, loading, signIn, signOut, refreshUser]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return ctx;
}
