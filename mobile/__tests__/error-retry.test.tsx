import React from 'react';
import { render, userEvent, waitFor } from '@testing-library/react-native';
import { ErrorState } from '../components/ErrorState';
import DashboardScreen from '../app/dashboard';
import { AuthProvider } from '../lib/AuthContext';
import { ApiError } from '../lib/api';

jest.mock('../lib/api', () => {
  const actual = jest.requireActual('../lib/api');
  return {
    ...actual,
    api: {
      ...actual.api,
      me: jest.fn(async () => ({ id: 'u1', email: 'u@example.com', role: 'USER' })),
      listResumes: jest.fn(),
      listApplications: jest.fn(),
    },
  };
});

const { api } = require('../lib/api');

describe('error retry', () => {
  it('ErrorState invokes onRetry when Try again is pressed', async () => {
    const onRetry = jest.fn();
    const screen = await render(<ErrorState message="Network down" onRetry={onRetry} />);
    const user = userEvent.setup();

    await user.press(screen.getByText('Try again'));
    expect(onRetry).toHaveBeenCalledTimes(1);
  });

  it('dashboard retries failed load via ErrorState', async () => {
    (api.listResumes as jest.Mock)
      .mockRejectedValueOnce(new ApiError(503, 'Service unavailable'))
      .mockResolvedValueOnce([{ id: 'r1', title: 'Primary', status: 'READY', primary: true }]);
    (api.listApplications as jest.Mock)
      .mockRejectedValueOnce(new ApiError(503, 'Service unavailable'))
      .mockResolvedValueOnce([]);

    const screen = await render(
      <AuthProvider>
        <DashboardScreen />
      </AuthProvider>
    );
    const user = userEvent.setup();

    await waitFor(() => {
      expect(screen.getByLabelText('error')).toBeTruthy();
    });

    await user.press(screen.getByText('Try again'));

    await waitFor(() => {
      expect(screen.getByText('Welcome')).toBeTruthy();
      expect(screen.getByText(/Resumes: 1/)).toBeTruthy();
    });
    expect(api.listResumes).toHaveBeenCalledTimes(2);
  });
});
