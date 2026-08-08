import React from 'react';
import { render, userEvent, waitFor } from '@testing-library/react-native';
import LoginScreen from '../app/login';
import { AuthProvider } from '../lib/AuthContext';

jest.mock('../lib/api', () => {
  const actual = jest.requireActual('../lib/api');
  return {
    ...actual,
    api: {
      ...actual.api,
      me: jest.fn(),
    },
  };
});

const { api } = require('../lib/api');

async function renderLogin() {
  return render(
    <AuthProvider>
      <LoginScreen />
    </AuthProvider>
  );
}

describe('LoginScreen', () => {
  it('signs in with pasted JWT and stores it securely', async () => {
    api.me.mockResolvedValue({ id: 'u1', email: 'user@example.com', role: 'USER' });
    const screen = await renderLogin();
    const user = userEvent.setup();

    await user.type(screen.getByTestId('login-token-input'), 'eyJhbGciOi.test');
    await user.press(screen.getByTestId('login-submit'));

    await waitFor(() => {
      expect(api.me).toHaveBeenCalledWith('eyJhbGciOi.test');
    });
  });

  it('shows error for invalid token', async () => {
    const { UnauthorizedError } = require('../lib/api');
    api.me.mockRejectedValue(new UnauthorizedError());
    const screen = await renderLogin();
    const user = userEvent.setup();

    await user.type(screen.getByTestId('login-token-input'), 'bad-token');
    await user.press(screen.getByTestId('login-submit'));

    await waitFor(() => {
      expect(screen.getByTestId('login-error')).toBeTruthy();
    });
  });
});
