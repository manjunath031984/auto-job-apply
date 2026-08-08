import React from 'react';
import { render, waitFor } from '@testing-library/react-native';
import Index from '../app/index';
import { AuthProvider } from '../lib/AuthContext';
import { setToken } from '../lib/auth';

jest.mock('../lib/api', () => {
  const actual = jest.requireActual('../lib/api');
  return {
    ...actual,
    api: {
      ...actual.api,
      me: jest.fn(async () => ({ id: 'u1', email: 'a@b.c', role: 'USER' })),
    },
  };
});

describe('route smoke / auth redirect', () => {
  it('redirects unauthenticated users to login', async () => {
    const screen = await render(
      <AuthProvider>
        <Index />
      </AuthProvider>
    );
    await waitFor(() => {
      expect(screen.getByTestId('redirect')).toHaveTextContent('redirect:/login');
    });
  });

  it('redirects authenticated users to dashboard', async () => {
    await setToken('valid-token');
    const screen = await render(
      <AuthProvider>
        <Index />
      </AuthProvider>
    );
    await waitFor(() => {
      expect(screen.getByTestId('redirect')).toHaveTextContent('redirect:/dashboard');
    });
  });
});
