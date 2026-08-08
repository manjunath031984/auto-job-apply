import React from 'react';
import { render, userEvent, waitFor } from '@testing-library/react-native';
import ApplicationReviewScreen from '../app/application-review/[id]';

const mockUpdateStatus = jest.fn();
const mockGetApplication = jest.fn();
const mockGetJob = jest.fn();

jest.mock('expo-router', () => ({
  useRouter: () => ({ push: jest.fn(), replace: jest.fn(), back: jest.fn() }),
  useLocalSearchParams: () => ({ id: 'app-1' }),
  router: { push: jest.fn(), replace: jest.fn() },
  Stack: Object.assign(({ children }: { children?: React.ReactNode }) => children, {
    Screen: () => null,
  }),
  Redirect: () => null,
  useSegments: () => ['application-review'],
}));

jest.mock('../lib/api', () => ({
  api: {
    getApplication: (...args: unknown[]) => mockGetApplication(...args),
    getJob: (...args: unknown[]) => mockGetJob(...args),
    updateApplicationStatus: (...args: unknown[]) => mockUpdateStatus(...args),
  },
}));

describe('ApplicationReviewScreen', () => {
  beforeEach(() => {
    mockGetApplication.mockResolvedValue({
      id: 'app-1',
      userId: 'u1',
      jobId: 'job-1',
      resumeId: 'r1',
      resumeVersionId: null,
      coverLetterId: 'c1',
      generatedResumeId: 'g1',
      status: 'USER_REVIEW',
      submittedAt: null,
      notes: 'prep',
      version: 1,
      answers: [],
      statusHistory: [],
    });
    mockGetJob.mockResolvedValue({
      id: 'job-1',
      title: 'Platform Engineer',
      company: 'Acme',
    });
    mockUpdateStatus.mockResolvedValue({
      id: 'app-1',
      status: 'SUBMITTED',
      submittedAt: '2026-08-08T00:00:00Z',
      jobId: 'job-1',
    });
  });

  it('keeps submit disabled until explicit confirmation', async () => {
    const screen = await render(<ApplicationReviewScreen />);
    const user = userEvent.setup();
    await waitFor(() => {
      expect(screen.getByTestId('application-status')).toBeTruthy();
    });

    const submit = screen.getByTestId('submit-application');
    expect(submit).toBeDisabled();

    await user.press(submit);
    expect(mockUpdateStatus).not.toHaveBeenCalled();
  });

  it('submits only with confirmSubmit=true after checkbox', async () => {
    const screen = await render(<ApplicationReviewScreen />);
    const user = userEvent.setup();
    await waitFor(() => {
      expect(screen.getByTestId('confirm-submit-checkbox')).toBeTruthy();
    });

    await user.press(screen.getByTestId('confirm-submit-checkbox'));
    await waitFor(() => {
      expect(screen.getByTestId('submit-application')).not.toBeDisabled();
    });
    await user.press(screen.getByTestId('submit-application'));

    await waitFor(() => {
      expect(mockUpdateStatus).toHaveBeenCalledWith('app-1', {
        status: 'SUBMITTED',
        confirmSubmit: true,
        note: 'Explicit mobile user confirmation',
      });
    });
    expect(await screen.findByTestId('review-success')).toBeTruthy();
  });
});
