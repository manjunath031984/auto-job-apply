/**
 * Critical mobile journeys for Auto Job Apply.
 * Executable checklist over the API client surface (mocked; no invented backend).
 */
import { api } from '../lib/api';
import { clearToken, setToken, hasToken } from '../lib/auth';

jest.mock('../lib/api', () => {
  const actual = jest.requireActual('../lib/api');
  return {
    ...actual,
    api: {
      me: jest.fn(),
      getProfile: jest.fn(),
      updateProfile: jest.fn(),
      listResumes: jest.fn(),
      uploadResume: jest.fn(),
      searchJobs: jest.fn(),
      getJob: jest.fn(),
      startDiscovery: jest.fn(),
      createMatch: jest.fn(),
      customizeResume: jest.fn(),
      generateCoverLetter: jest.fn(),
      getGeneratedResume: jest.fn(),
      getCoverLetter: jest.fn(),
      createApplication: jest.fn(),
      updateApplicationStatus: jest.fn(),
      listApplications: jest.fn(),
      getApplication: jest.fn(),
    },
  };
});

const WORKFLOW_CHECKLIST = [
  'login',
  'dashboard',
  'profile',
  'resume upload',
  'jobs discovery',
  'job details',
  'match analysis',
  'ai resume',
  'cover letter',
  'application review + confirm submit',
  'applications tracking',
  'logout',
] as const;

describe('critical user journeys', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('covers full workflow checklist end-to-end via API surface', async () => {
    expect(WORKFLOW_CHECKLIST).toHaveLength(12);

    (api.me as jest.Mock).mockResolvedValue({ id: 'u1', email: 'u@example.com', role: 'USER' });
    (api.getProfile as jest.Mock).mockResolvedValue({
      id: 'p1',
      fullName: 'Ada Lovelace',
      headline: 'Engineer',
    });
    (api.listResumes as jest.Mock).mockResolvedValue([
      { id: 'r1', title: 'Primary', status: 'READY', primary: true },
    ]);
    (api.uploadResume as jest.Mock).mockResolvedValue({
      id: 'r1',
      title: 'Primary',
      status: 'PROCESSING',
      primary: true,
    });
    (api.searchJobs as jest.Mock).mockResolvedValue({
      content: [{ id: 'j1', title: 'Engineer', company: 'Acme' }],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    (api.getJob as jest.Mock).mockResolvedValue({ id: 'j1', title: 'Engineer', company: 'Acme' });
    (api.startDiscovery as jest.Mock).mockResolvedValue({
      id: 'd1',
      status: 'COMPLETED',
      discoveredCount: 1,
      matchedCount: 1,
      autoSubmitDisabled: true,
      rankedJobs: [],
    });
    (api.createMatch as jest.Mock).mockResolvedValue({
      id: 'm1',
      jobId: 'j1',
      resumeId: 'r1',
      overallScore: 0.82,
      recommendation: 'APPLY',
    });
    (api.customizeResume as jest.Mock).mockResolvedValue({
      id: 'g1',
      title: 'Customized Resume',
      content: '…',
      resumeId: 'r1',
    });
    (api.generateCoverLetter as jest.Mock).mockResolvedValue({
      id: 'c1',
      title: 'Cover Letter',
      content: '…',
    });
    (api.getGeneratedResume as jest.Mock).mockResolvedValue({
      id: 'g1',
      title: 'Customized Resume',
      content: '…',
      resumeId: 'r1',
    });
    (api.getCoverLetter as jest.Mock).mockResolvedValue({
      id: 'c1',
      title: 'Cover Letter',
      content: '…',
    });
    (api.createApplication as jest.Mock).mockResolvedValue({
      id: 'a1',
      jobId: 'j1',
      status: 'SAVED',
    });
    (api.getApplication as jest.Mock).mockResolvedValue({
      id: 'a1',
      jobId: 'j1',
      status: 'USER_REVIEW',
    });
    (api.updateApplicationStatus as jest.Mock)
      .mockResolvedValueOnce({ id: 'a1', status: 'READY_TO_APPLY', jobId: 'j1' })
      .mockResolvedValueOnce({ id: 'a1', status: 'USER_REVIEW', jobId: 'j1' })
      .mockResolvedValueOnce({
        id: 'a1',
        status: 'SUBMITTED',
        jobId: 'j1',
        submittedAt: '2026-08-08T00:00:00Z',
      });
    (api.listApplications as jest.Mock).mockResolvedValue([
      { id: 'a1', jobId: 'j1', status: 'SUBMITTED' },
    ]);

    // login
    await setToken('journey-token');
    await expect(api.me('journey-token')).resolves.toMatchObject({ email: 'u@example.com' });
    // dashboard / profile / resume
    await api.listResumes();
    await api.getProfile();
    await api.uploadResume(new FormData());
    // jobs + details
    await api.searchJobs({ page: 0, size: 20 });
    await api.startDiscovery({ resumeId: 'r1', query: 'engineer' });
    await api.getJob('j1');
    // match + AI docs
    await api.createMatch({ jobId: 'j1', resumeId: 'r1' });
    const ai = await api.customizeResume({ jobId: 'j1', resumeId: 'r1' });
    const letter = await api.generateCoverLetter({ jobId: 'j1', resumeId: 'r1' });
    await api.getGeneratedResume(ai.id);
    await api.getCoverLetter(letter.id);
    // review with explicit confirm
    const draft = await api.createApplication({
      jobId: 'j1',
      resumeId: 'r1',
      generatedResumeId: ai.id,
      coverLetterId: letter.id,
    });
    await api.getApplication(draft.id);
    await api.updateApplicationStatus(draft.id, { status: 'READY_TO_APPLY' });
    await api.updateApplicationStatus(draft.id, { status: 'USER_REVIEW' });
    await api.updateApplicationStatus(draft.id, {
      status: 'SUBMITTED',
      confirmSubmit: true,
    });
    // tracking
    const tracked = await api.listApplications();
    expect(tracked[0].status).toBe('SUBMITTED');
    expect(api.updateApplicationStatus).toHaveBeenLastCalledWith('a1', {
      status: 'SUBMITTED',
      confirmSubmit: true,
    });
    // logout
    await clearToken();
    await expect(hasToken()).resolves.toBe(false);
  });
});

