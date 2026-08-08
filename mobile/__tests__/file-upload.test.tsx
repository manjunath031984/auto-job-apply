import React from 'react';
import { render, userEvent, waitFor } from '@testing-library/react-native';
import * as DocumentPicker from 'expo-document-picker';
import ResumeScreen from '../app/resume';

jest.mock('expo-document-picker', () => ({
  getDocumentAsync: jest.fn(),
}));

jest.mock('../lib/api', () => ({
  api: {
    listResumes: jest.fn(),
    uploadResume: jest.fn(),
    reprocessResume: jest.fn(),
  },
}));

const { api } = require('../lib/api');

describe('resume file upload', () => {
  beforeEach(() => {
    (api.listResumes as jest.Mock).mockResolvedValue([]);
    (api.uploadResume as jest.Mock).mockResolvedValue({
      id: 'r1',
      title: 'My Resume',
      status: 'PROCESSING',
      primary: true,
    });
    (DocumentPicker.getDocumentAsync as jest.Mock).mockResolvedValue({
      canceled: false,
      assets: [
        {
          uri: 'file:///cache/resume.pdf',
          name: 'resume.pdf',
          mimeType: 'application/pdf',
          size: 2048,
        },
      ],
    });
  });

  it(
    'picks a document then calls uploadResume API',
    async () => {
      const screen = await render(<ResumeScreen />);
      const user = userEvent.setup();

      await waitFor(() => {
        expect(screen.getByTestId('resume-pick')).toBeTruthy();
      });

      await user.press(screen.getByTestId('resume-pick'));

      await waitFor(() => {
        expect(DocumentPicker.getDocumentAsync).toHaveBeenCalledWith(
          expect.objectContaining({
            copyToCacheDirectory: true,
            multiple: false,
          })
        );
        expect(screen.getByText('resume.pdf')).toBeTruthy();
      });

      await user.press(screen.getByTestId('resume-upload'));

      await waitFor(() => {
        expect(api.uploadResume).toHaveBeenCalledTimes(1);
        expect(api.uploadResume).toHaveBeenCalledWith(expect.any(FormData));
      });

      await waitFor(() => {
        expect(screen.getByText(/Uploaded/i)).toBeTruthy();
        expect(screen.getByText(/My Resume/i)).toBeTruthy();
      });
    },
    15000
  );

  it('does not upload when picker is canceled', async () => {
    (DocumentPicker.getDocumentAsync as jest.Mock).mockResolvedValue({
      canceled: true,
      assets: [],
    });

    const screen = await render(<ResumeScreen />);
    const user = userEvent.setup();

    await waitFor(() => {
      expect(screen.getByTestId('resume-pick')).toBeTruthy();
    });

    await user.press(screen.getByTestId('resume-pick'));
    expect(screen.queryByText('resume.pdf')).toBeNull();
    expect(api.uploadResume).not.toHaveBeenCalled();
  });
});
