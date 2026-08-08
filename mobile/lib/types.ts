export type MeResponse = {
  id: string;
  email: string;
  role: string;
};

export type Profile = {
  id: string;
  userId: string;
  fullName: string | null;
  phone: string | null;
  location: string | null;
  headline: string | null;
  summary: string | null;
  linkedinUrl: string | null;
  githubUrl: string | null;
  portfolioUrl: string | null;
  preferences: Record<string, unknown> | null;
};

export type UpdateProfileRequest = {
  fullName?: string;
  phone?: string;
  location?: string;
  headline?: string;
  summary?: string;
  linkedinUrl?: string;
  githubUrl?: string;
  portfolioUrl?: string;
  preferences?: Record<string, unknown>;
};

export type Resume = {
  id: string;
  userId: string;
  title: string;
  storagePath: string | null;
  originalFilename: string | null;
  contentType: string | null;
  fileSizeBytes: number | null;
  status: string;
  primary: boolean;
  failureReason: string | null;
  processingStartedAt: string | null;
  processingCompletedAt: string | null;
};

export type Job = {
  id: string;
  externalId: string | null;
  source: string | null;
  title: string;
  company: string | null;
  location: string | null;
  description: string | null;
  skills: string[] | null;
  experienceYears: number | null;
  experience: string | null;
  salaryMin: number | null;
  salaryMax: number | null;
  salaryCurrency: string | null;
  employmentType: string | null;
  sourceUrl: string | null;
  postedDate: string | null;
  createdByUserId: string | null;
};

export type JobPage = {
  content: Job[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};

export type Match = {
  id: string;
  userId: string;
  jobId: string;
  resumeId: string;
  overallScore: number | null;
  skillScore: number | null;
  experienceMatch: number | null;
  semanticScore: number | null;
  matchedSkills: string[] | null;
  missingSkills: string[] | null;
  strengths: string[] | null;
  gaps: string[] | null;
  recommendation: string | null;
  rationale: string | null;
  extractedRequiredSkills: string[] | null;
};

export type GeneratedResume = {
  id: string;
  userId: string;
  applicationId: string | null;
  resumeId: string | null;
  title: string;
  content: string;
  storagePath: string | null;
};

export type CoverLetter = {
  id: string;
  userId: string;
  applicationId: string | null;
  title: string;
  content: string;
  storagePath: string | null;
};

export type ApplicationAnswer = {
  id: string;
  applicationId: string;
  question: string;
  answer: string | null;
};

export type StatusHistory = {
  id: string;
  fromStatus: string | null;
  toStatus: string;
  changedBy: string | null;
  createdAt: string;
};

export type Application = {
  id: string;
  userId: string;
  jobId: string;
  resumeId: string | null;
  resumeVersionId: string | null;
  coverLetterId: string | null;
  generatedResumeId: string | null;
  status: string;
  submittedAt: string | null;
  notes: string | null;
  version: number;
  answers: ApplicationAnswer[] | null;
  statusHistory: StatusHistory[] | null;
};

export type DiscoveryRun = {
  id: string;
  userId: string;
  resumeId: string | null;
  status: string;
  source: string | null;
  query: string | null;
  discoveredCount: number;
  matchedCount: number;
  rankedJobs: RankedJob[] | null;
  errorMessage: string | null;
  autoSubmitDisabled: boolean;
  reviewRequiredMessage: string | null;
  pipeline: Record<string, unknown> | null;
};

export type RankedJob = {
  jobId: string;
  title: string;
  company: string | null;
  sourceUrl: string | null;
  rankScore: number;
  recommendation: string | null;
  matchedSkills: string[] | null;
  missingSkills: string[] | null;
};

export type ApiErrorBody = {
  timestamp?: string;
  status?: number;
  error?: string;
  code?: string;
  message?: string;
  path?: string;
};

export type ApplicationStatus =
  | 'SAVED'
  | 'READY_TO_APPLY'
  | 'USER_REVIEW'
  | 'SUBMITTED'
  | 'REJECTED'
  | 'INTERVIEW'
  | 'OFFER'
  | 'WITHDRAWN';
