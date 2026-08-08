import { clearToken, getToken } from './auth';
import { describeNetworkIssue, isNetworkFailure } from './network';
import type {
  Application,
  CoverLetter,
  DiscoveryRun,
  GeneratedResume,
  Job,
  JobPage,
  Match,
  MeResponse,
  Profile,
  Resume,
  UpdateProfileRequest,
} from './types';

export const DEFAULT_API_BASE_URL = 'http://10.0.2.2:8080/api/v1';

export function getApiBaseUrl(): string {
  const fromEnv = process.env.EXPO_PUBLIC_API_BASE_URL?.trim();
  return (fromEnv && fromEnv.length > 0 ? fromEnv : DEFAULT_API_BASE_URL).replace(/\/$/, '');
}

export class ApiError extends Error {
  status: number;
  code?: string;
  userMessage: string;

  constructor(status: number, message: string, code?: string) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.userMessage = message;
  }
}

export class UnauthorizedError extends ApiError {
  constructor(message = 'Session expired. Please sign in again.') {
    super(401, message, 'UNAUTHORIZED');
    this.name = 'UnauthorizedError';
  }
}

type RequestOptions = {
  method?: string;
  body?: unknown;
  token?: string | null;
  formData?: FormData;
  headers?: Record<string, string>;
  signal?: AbortSignal;
  skipAuthClear?: boolean;
};

async function parseJsonSafe(response: Response): Promise<unknown> {
  const text = await response.text();
  if (!text) {
    return null;
  }
  try {
    return JSON.parse(text);
  } catch {
    return { message: text };
  }
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const baseUrl = getApiBaseUrl();
  const url = path.startsWith('http') ? path : `${baseUrl}${path.startsWith('/') ? '' : '/'}${path}`;
  const token = options.token === undefined ? await getToken() : options.token;

  const headers: Record<string, string> = {
    Accept: 'application/json',
    ...(options.headers ?? {}),
  };

  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  let body: BodyInit | undefined;
  if (options.formData) {
    body = options.formData;
  } else if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json';
    body = JSON.stringify(options.body);
  }

  let response: Response;
  try {
    response = await fetch(url, {
      method: options.method ?? (options.body || options.formData ? 'POST' : 'GET'),
      headers,
      body,
      signal: options.signal,
    });
  } catch (error) {
    if (isNetworkFailure(error)) {
      const issue = describeNetworkIssue(error);
      throw new ApiError(0, issue.message, issue.kind.toUpperCase());
    }
    throw error;
  }

  if (response.status === 401) {
    if (!options.skipAuthClear) {
      await clearToken();
    }
    throw new UnauthorizedError();
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const payload = await parseJsonSafe(response);
  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    let code: string | undefined;
    if (payload && typeof payload === 'object') {
      const body = payload as { message?: unknown; code?: unknown };
      if (typeof body.message === 'string' && body.message.trim()) {
        message = body.message;
      }
      if (body.code != null) {
        code = String(body.code);
      }
    }
    throw new ApiError(response.status, message, code);
  }

  return payload as T;
}

export const api = {
  me: (token?: string) =>
    apiRequest<MeResponse>('/auth/me', { token, skipAuthClear: Boolean(token) }),

  getProfile: () => apiRequest<Profile>('/profiles/me'),
  updateProfile: (body: UpdateProfileRequest) =>
    apiRequest<Profile>('/profiles/me', { method: 'PUT', body }),

  listResumes: () => apiRequest<Resume[]>('/resumes'),
  getResume: (id: string) => apiRequest<Resume>(`/resumes/${id}`),
  uploadResume: (formData: FormData) =>
    apiRequest<Resume>('/resumes/upload', { method: 'POST', formData }),
  reprocessResume: (id: string) =>
    apiRequest<Resume>(`/resumes/${id}/reprocess`, { method: 'POST' }),

  searchJobs: (params: Record<string, string | number | undefined> = {}) => {
    const qs = new URLSearchParams();
    Object.entries(params).forEach(([key, value]) => {
      if (value !== undefined && value !== '') {
        qs.set(key, String(value));
      }
    });
    const query = qs.toString();
    return apiRequest<JobPage>(`/jobs${query ? `?${query}` : ''}`);
  },
  getJob: (id: string) => apiRequest<Job>(`/jobs/${id}`),

  startDiscovery: (body: { resumeId?: string; query?: string; limit?: number }) =>
    apiRequest<DiscoveryRun>('/discovery/runs', { method: 'POST', body }),
  listDiscoveryRuns: () => apiRequest<DiscoveryRun[]>('/discovery/runs'),
  getDiscoveryRun: (id: string) => apiRequest<DiscoveryRun>(`/discovery/runs/${id}`),

  createMatch: (body: { jobId: string; resumeId: string }) =>
    apiRequest<Match>('/matches', { method: 'POST', body }),
  listMatches: () => apiRequest<Match[]>('/matches'),
  getMatch: (id: string) => apiRequest<Match>(`/matches/${id}`),

  customizeResume: (body: { jobId: string; resumeId: string; applicationId?: string }) =>
    apiRequest<GeneratedResume>('/ai/resumes/customize', { method: 'POST', body }),
  generateCoverLetter: (body: { jobId: string; resumeId: string; applicationId?: string }) =>
    apiRequest<CoverLetter>('/ai/cover-letters/generate', { method: 'POST', body }),
  getGeneratedResume: (id: string) => apiRequest<GeneratedResume>(`/generated-resumes/${id}`),
  getCoverLetter: (id: string) => apiRequest<CoverLetter>(`/cover-letters/${id}`),

  listApplications: () => apiRequest<Application[]>('/applications'),
  getApplication: (id: string) => apiRequest<Application>(`/applications/${id}`),
  createApplication: (body: {
    jobId: string;
    resumeId?: string;
    resumeVersionId?: string;
    coverLetterId?: string;
    generatedResumeId?: string;
    notes?: string;
    idempotencyKey?: string;
  }) => apiRequest<Application>('/applications', { method: 'POST', body }),
  updateApplication: (
    id: string,
    body: {
      resumeId?: string;
      resumeVersionId?: string;
      coverLetterId?: string;
      generatedResumeId?: string;
      notes?: string;
    }
  ) => apiRequest<Application>(`/applications/${id}`, { method: 'PUT', body }),
  updateApplicationStatus: (
    id: string,
    body: { status: string; note?: string; confirmSubmit?: boolean }
  ) => apiRequest<Application>(`/applications/${id}/status`, { method: 'PUT', body }),
};
