export type ApplicationStatus =
  | "SAVED"
  | "READY_TO_APPLY"
  | "USER_REVIEW"
  | "SUBMITTED"
  | "REJECTED"
  | "INTERVIEW"
  | "OFFER"
  | "WITHDRAWN";

export const APPLICATION_STATUSES: ApplicationStatus[] = [
  "SAVED",
  "READY_TO_APPLY",
  "USER_REVIEW",
  "SUBMITTED",
  "REJECTED",
  "INTERVIEW",
  "OFFER",
  "WITHDRAWN",
];

export interface ApiErrorBody {
  timestamp?: string;
  status: number;
  error?: string;
  code?: string;
  message: string;
  path?: string;
  fieldErrors?: Array<{
    field: string;
    message: string;
    rejectedValue?: string | null;
  }>;
}

export interface MeResponse {
  id: string;
  email: string;
  role: string;
}

export interface Profile {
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
}

export interface UpdateProfileRequest {
  fullName?: string;
  phone?: string;
  location?: string;
  headline?: string;
  summary?: string;
  linkedinUrl?: string;
  githubUrl?: string;
  portfolioUrl?: string;
  preferences?: Record<string, unknown>;
}

export interface Resume {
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
}

export interface Job {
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
}

export interface JobPage {
  content: Job[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface Match {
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
}

export interface Answer {
  id: string;
  applicationId: string;
  question: string;
  answer: string | null;
}

export interface StatusHistory {
  id: string;
  fromStatus: string | null;
  toStatus: string;
  changedBy: string | null;
  createdAt: string;
}

export interface Application {
  id: string;
  userId: string;
  jobId: string;
  resumeId: string | null;
  resumeVersionId: string | null;
  coverLetterId: string | null;
  generatedResumeId: string | null;
  status: ApplicationStatus;
  submittedAt: string | null;
  notes: string | null;
  version: number;
  answers: Answer[];
  statusHistory: StatusHistory[];
}

export interface UpdateApplicationStatusRequest {
  status: ApplicationStatus;
  note?: string;
  confirmSubmit?: boolean;
}

export interface GeneratedResume {
  id: string;
  userId: string;
  applicationId: string | null;
  resumeId: string | null;
  title: string;
  content: string;
  storagePath: string | null;
}

export interface CoverLetter {
  id: string;
  userId: string;
  applicationId: string | null;
  title: string;
  content: string;
  storagePath: string | null;
}

export interface RankedJob {
  jobId: string;
  title: string;
  company: string | null;
  sourceUrl: string | null;
  rankScore: number;
  recommendation: string | null;
  matchedSkills: string[] | null;
  missingSkills: string[] | null;
}

export interface DiscoveryRun {
  id: string;
  userId: string;
  resumeId: string | null;
  status: string;
  source: string | null;
  query: string | null;
  discoveredCount: number;
  matchedCount: number;
  rankedJobs: RankedJob[];
  errorMessage: string | null;
  autoSubmitDisabled: boolean;
  reviewRequiredMessage: string | null;
  pipeline: Record<string, unknown> | null;
}

export interface StartDiscoveryRequest {
  resumeId?: string;
  query?: string;
  limit?: number;
}
