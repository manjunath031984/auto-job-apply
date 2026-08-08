import { useCallback, useState } from 'react';
import { Text } from 'react-native';
import { useFocusEffect } from '@react-navigation/native';
import { ErrorState } from '../components/ErrorState';
import { LoadingState } from '../components/LoadingState';
import { Screen } from '../components/Screen';
import { Button, Field, Label, Title } from '../components/ui';
import { api } from '../lib/api';
import { toUserFacingError } from '../lib/network';
import type { Profile } from '../lib/types';

export default function ProfileScreen() {
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [profile, setProfile] = useState<Profile | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setProfile(await api.getProfile());
    } catch (err) {
      setError(toUserFacingError(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useFocusEffect(
    useCallback(() => {
      void load();
    }, [load])
  );

  async function save() {
    if (!profile) return;
    setSaving(true);
    setMessage(null);
    setError(null);
    try {
      const updated = await api.updateProfile({
        fullName: profile.fullName ?? undefined,
        phone: profile.phone ?? undefined,
        location: profile.location ?? undefined,
        headline: profile.headline ?? undefined,
        summary: profile.summary ?? undefined,
        linkedinUrl: profile.linkedinUrl ?? undefined,
        githubUrl: profile.githubUrl ?? undefined,
        portfolioUrl: profile.portfolioUrl ?? undefined,
      });
      setProfile(updated);
      setMessage('Profile saved.');
    } catch (err) {
      setError(toUserFacingError(err));
    } finally {
      setSaving(false);
    }
  }

  if (loading) return <LoadingState />;
  if (error && !profile) return <ErrorState message={error} onRetry={load} />;
  if (!profile) return <ErrorState message="Profile not found." onRetry={load} />;

  const set =
    (key: keyof Profile) =>
    (value: string) =>
      setProfile((prev) => (prev ? { ...prev, [key]: value } : prev));

  return (
    <Screen>
      <Title>Your profile</Title>
      <Label>Full name</Label>
      <Field value={profile.fullName ?? ''} onChangeText={set('fullName')} />
      <Label>Phone</Label>
      <Field value={profile.phone ?? ''} onChangeText={set('phone')} keyboardType="phone-pad" />
      <Label>Location</Label>
      <Field value={profile.location ?? ''} onChangeText={set('location')} />
      <Label>Headline</Label>
      <Field value={profile.headline ?? ''} onChangeText={set('headline')} />
      <Label>Summary</Label>
      <Field
        value={profile.summary ?? ''}
        onChangeText={set('summary')}
        multiline
        numberOfLines={4}
        style={{ minHeight: 100 }}
        textAlignVertical="top"
      />
      <Label>LinkedIn</Label>
      <Field value={profile.linkedinUrl ?? ''} onChangeText={set('linkedinUrl')} />
      <Label>GitHub</Label>
      <Field value={profile.githubUrl ?? ''} onChangeText={set('githubUrl')} />
      <Label>Portfolio</Label>
      <Field value={profile.portfolioUrl ?? ''} onChangeText={set('portfolioUrl')} />
      {error ? <Text style={{ color: '#B91C1C' }}>{error}</Text> : null}
      {message ? <Text style={{ color: '#0F766E' }}>{message}</Text> : null}
      <Button label={saving ? 'Saving…' : 'Save profile'} onPress={save} disabled={saving} />
    </Screen>
  );
}
