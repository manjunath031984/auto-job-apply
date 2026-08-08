export type NetworkIssueKind = 'offline' | 'timeout' | 'server' | 'unknown';

export type NetworkIssue = {
  kind: NetworkIssueKind;
  message: string;
};

const OFFLINE_PATTERNS = [
  /network request failed/i,
  /failed to fetch/i,
  /network error/i,
  /internet/i,
  /offline/i,
  /timed out/i,
  /timeout/i,
  /econnrefused/i,
  /enotfound/i,
];

export function isNetworkFailure(error: unknown): boolean {
  if (!(error instanceof Error)) {
    return false;
  }
  if (error.name === 'AbortError') {
    return true;
  }
  return OFFLINE_PATTERNS.some((pattern) => pattern.test(error.message));
}

export function describeNetworkIssue(error: unknown): NetworkIssue {
  if (error instanceof Error && error.name === 'AbortError') {
    return {
      kind: 'timeout',
      message: 'The request timed out. Check your connection and try again.',
    };
  }

  if (isNetworkFailure(error)) {
    return {
      kind: 'offline',
      message:
        'Unable to reach the server. You may be offline or on a poor network. Verify the API is running and EXPO_PUBLIC_API_BASE_URL is correct.',
    };
  }

  return {
    kind: 'unknown',
    message: error instanceof Error ? error.message : 'Something went wrong.',
  };
}

export function toUserFacingError(error: unknown): string {
  if (error && typeof error === 'object' && 'userMessage' in error) {
    const msg = (error as { userMessage?: unknown }).userMessage;
    if (typeof msg === 'string' && msg.trim()) {
      return msg;
    }
  }
  return describeNetworkIssue(error).message;
}

/** Soft connectivity probe — does not require auth. */
export async function probeConnectivity(
  baseUrl: string,
  timeoutMs = 4000
): Promise<boolean> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    await fetch(baseUrl.replace(/\/api\/v1\/?$/, '/actuator/health'), {
      method: 'GET',
      signal: controller.signal,
    });
    return true;
  } catch {
    return false;
  } finally {
    clearTimeout(timer);
  }
}
