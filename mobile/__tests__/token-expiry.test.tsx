import * as SecureStore from 'expo-secure-store';
import { render, waitFor } from '@testing-library/react-native';
import React from 'react';
import Index from '../app/index';
import { AUTH_TOKEN_KEY, getToken, setToken } from '../lib/auth';
import { AuthProvider } from '../lib/AuthContext';
import { apiRequest, UnauthorizedError } from '../lib/api';

describe('token expiry / 401 handling', () => {
  const originalFetch = global.fetch;

  afterEach(() => {
    global.fetch = originalFetch;
  });

  it('clears SecureStore when apiRequest receives 401', async () => {
    await setToken('expired-jwt');
    global.fetch = jest.fn(async () =>
      Promise.resolve({
        ok: false,
        status: 401,
        text: async () => JSON.stringify({ code: 'UNAUTHORIZED', message: 'expired' }),
      })
    ) as unknown as typeof fetch;

    await expect(apiRequest('/applications')).rejects.toBeInstanceOf(UnauthorizedError);
    expect(SecureStore.deleteItemAsync).toHaveBeenCalledWith(AUTH_TOKEN_KEY);
    await expect(getToken()).resolves.toBeNull();
  });

  it('redirects to login after 401 clears the session', async () => {
    await setToken('stale-token');
    global.fetch = jest.fn(async () =>
      Promise.resolve({
        ok: false,
        status: 401,
        text: async () => JSON.stringify({ code: 'UNAUTHORIZED', message: 'expired' }),
      })
    ) as unknown as typeof fetch;

    const screen = await render(
      <AuthProvider>
        <Index />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('redirect')).toHaveTextContent('redirect:/login');
    });
    expect(SecureStore.deleteItemAsync).toHaveBeenCalledWith(AUTH_TOKEN_KEY);
    await expect(getToken()).resolves.toBeNull();
  });
});
