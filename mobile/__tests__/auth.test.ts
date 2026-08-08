import * as SecureStore from 'expo-secure-store';
import {
  AUTH_TOKEN_KEY,
  clearToken,
  getToken,
  hasToken,
  setToken,
  subscribeToken,
} from '../lib/auth';

describe('auth SecureStore helpers', () => {
  it('stores and reads JWT from SecureStore (not AsyncStorage)', async () => {
    expect(await hasToken()).toBe(false);
    await setToken('  test-jwt-token  ');
    expect(SecureStore.setItemAsync).toHaveBeenCalledWith(AUTH_TOKEN_KEY, 'test-jwt-token');
    await expect(getToken()).resolves.toBe('test-jwt-token');
    await expect(hasToken()).resolves.toBe(true);
  });

  it('rejects empty tokens', async () => {
    await expect(setToken('   ')).rejects.toThrow('Token cannot be empty');
  });

  it('clears token and notifies subscribers', async () => {
    const listener = jest.fn();
    const unsubscribe = subscribeToken(listener);
    await setToken('abc');
    expect(listener).toHaveBeenCalledWith('abc');
    await clearToken();
    expect(SecureStore.deleteItemAsync).toHaveBeenCalledWith(AUTH_TOKEN_KEY);
    expect(listener).toHaveBeenCalledWith(null);
    unsubscribe();
  });
});
