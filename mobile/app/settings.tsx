import { useState } from 'react';
import { Text } from 'react-native';
import { Screen } from '../components/Screen';
import { Button, Card, Subtitle, Title } from '../components/ui';
import { getApiBaseUrl } from '../lib/api';
import { useAuth } from '../lib/AuthContext';

export default function SettingsScreen() {
  const { user, signOut } = useAuth();
  const [loggingOut, setLoggingOut] = useState(false);

  async function onLogout() {
    setLoggingOut(true);
    try {
      await signOut();
    } finally {
      setLoggingOut(false);
    }
  }

  return (
    <Screen>
      <Title>Settings</Title>
      <Subtitle>Account and environment. Tokens live in SecureStore only.</Subtitle>

      <Card>
        <Text style={{ fontWeight: '700', color: '#0F172A' }}>Signed in as</Text>
        <Text style={{ color: '#475569' }}>{user?.email ?? 'Unknown'}</Text>
        <Text style={{ color: '#64748B' }}>Role: {user?.role ?? '—'}</Text>
      </Card>

      <Card>
        <Text style={{ fontWeight: '700', color: '#0F172A' }}>API base URL</Text>
        <Text style={{ color: '#475569' }}>{getApiBaseUrl()}</Text>
        <Text style={{ color: '#94A3B8', fontSize: 12 }}>
          Configure via EXPO_PUBLIC_API_BASE_URL. Default targets the Android emulator host loopback.
        </Text>
      </Card>

      <Button
        testID="logout-button"
        label={loggingOut ? 'Signing out…' : 'Log out'}
        variant="danger"
        onPress={onLogout}
        disabled={loggingOut}
      />
    </Screen>
  );
}
