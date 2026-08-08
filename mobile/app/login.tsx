import { useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { Screen } from '../components/Screen';
import { Button, Field, Label, Subtitle, Title } from '../components/ui';
import { useAuth } from '../lib/AuthContext';
import { getApiBaseUrl } from '../lib/api';

export default function LoginScreen() {
  const { signIn } = useAuth();
  const [token, setTokenInput] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit() {
    setError(null);
    setSubmitting(true);
    try {
      await signIn(token);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to sign in.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Screen>
      <View style={styles.hero}>
        <Text style={styles.brand}>Auto Job Apply</Text>
        <Title>Sign in</Title>
        <Subtitle>
          Paste your Supabase access token (JWT). Tokens are stored in SecureStore — never in
          AsyncStorage. No API keys are embedded in this app.
        </Subtitle>
      </View>

      <Label>Supabase access token</Label>
      <Field
        testID="login-token-input"
        value={token}
        onChangeText={setTokenInput}
        placeholder="eyJhbGciOi…"
        multiline
        numberOfLines={4}
        style={styles.tokenInput}
        autoCorrect={false}
        textAlignVertical="top"
      />

      {error ? (
        <Text testID="login-error" style={styles.error}>
          {error}
        </Text>
      ) : null}

      <Button
        testID="login-submit"
        label={submitting ? 'Signing in…' : 'Continue'}
        onPress={onSubmit}
        disabled={submitting || !token.trim()}
      />

      <Text style={styles.meta}>API: {getApiBaseUrl()}</Text>
    </Screen>
  );
}

const styles = StyleSheet.create({
  hero: {
    gap: 8,
    marginBottom: 8,
    marginTop: 24,
  },
  brand: {
    fontSize: 13,
    fontWeight: '700',
    color: '#0F766E',
    letterSpacing: 0.4,
    textTransform: 'uppercase',
  },
  tokenInput: {
    minHeight: 110,
  },
  error: {
    color: '#B91C1C',
    fontSize: 14,
  },
  meta: {
    marginTop: 8,
    fontSize: 12,
    color: '#94A3B8',
  },
});
