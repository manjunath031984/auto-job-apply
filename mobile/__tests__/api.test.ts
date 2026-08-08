import { apiRequest, DEFAULT_API_BASE_URL, getApiBaseUrl, UnauthorizedError } from '../lib/api';
import { AUTH_TOKEN_KEY, setToken } from '../lib/auth';
import * as SecureStore from 'expo-secure-store';

describe('api client', () => {
  const originalFetch = global.fetch;
  const originalEnv = process.env.EXPO_PUBLIC_API_BASE_URL;

  afterEach(() => {
    global.fetch = originalFetch;
    process.env.EXPO_PUBLIC_API_BASE_URL = originalEnv;
  });

  it('defaults API base URL for Android emulator loopback', () => {
    delete process.env.EXPO_PUBLIC_API_BASE_URL;
    expect(getApiBaseUrl()).toBe(DEFAULT_API_BASE_URL);
    expect(DEFAULT_API_BASE_URL).toContain('10.0.2.2');
  });

  it('attaches Bearer token from SecureStore', async () => {
    await setToken('secure-jwt');
    global.fetch = jest.fn(async () =>
      Promise.resolve({
        ok: true,
        status: 200,
        text: async () => JSON.stringify({ id: '1', email: 'a@b.c', role: 'USER' }),
      })
    ) as unknown as typeof fetch;

    await apiRequest('/auth/me');
    expect(global.fetch).toHaveBeenCalledWith(
      expect.stringContaining('/auth/me'),
      expect.objectContaining({
        headers: expect.objectContaining({
          Authorization: 'Bearer secure-jwt',
        }),
      })
    );
  });

  it('clears SecureStore token on 401', async () => {
    await setToken('expired');
    global.fetch = jest.fn(async () =>
      Promise.resolve({
        ok: false,
        status: 401,
        text: async () => JSON.stringify({ code: 'UNAUTHORIZED', message: 'expired' }),
      })
    ) as unknown as typeof fetch;

    await expect(apiRequest('/profiles/me')).rejects.toBeInstanceOf(UnauthorizedError);
    expect(SecureStore.deleteItemAsync).toHaveBeenCalledWith(AUTH_TOKEN_KEY);
  });

  it('maps network failures to friendly ApiError', async () => {
    global.fetch = jest.fn(async () => {
      throw new TypeError('Network request failed');
    }) as unknown as typeof fetch;

    await expect(apiRequest('/jobs')).rejects.toMatchObject({
      name: 'ApiError',
      status: 0,
      message: expect.stringMatching(/offline|network|server/i),
    });
  });
});
