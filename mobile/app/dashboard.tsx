import { useRouter } from 'expo-router';
import { useCallback, useState } from 'react';
import { Text } from 'react-native';
import { useFocusEffect } from '@react-navigation/native';
import { EmptyState } from '../components/EmptyState';
import { ErrorState } from '../components/ErrorState';
import { LoadingState } from '../components/LoadingState';
import { Screen } from '../components/Screen';
import { Card, RowLink, Subtitle, Title } from '../components/ui';
import { api } from '../lib/api';
import { useAuth } from '../lib/AuthContext';
import { toUserFacingError } from '../lib/network';
import type { Application, Resume } from '../lib/types';

export default function DashboardScreen() {
  const { user } = useAuth();
  const router = useRouter();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [resumes, setResumes] = useState<Resume[]>([]);
  const [applications, setApplications] = useState<Application[]>([]);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [r, a] = await Promise.all([api.listResumes(), api.listApplications()]);
      setResumes(r);
      setApplications(a);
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

  if (loading) return <LoadingState message="Loading dashboard…" />;
  if (error) return <ErrorState message={error} onRetry={load} />;

  const primary = resumes.find((r) => r.primary) ?? resumes[0];
  const openApps = applications.filter((a) => a.status !== 'WITHDRAWN' && a.status !== 'REJECTED');

  return (
    <Screen>
      <Title>Welcome</Title>
      <Subtitle>{user?.email ?? 'Signed in'}</Subtitle>

      <Card>
        <Text style={{ fontWeight: '700', color: '#0F172A' }}>Snapshot</Text>
        <Text style={{ color: '#475569' }}>Resumes: {resumes.length}</Text>
        <Text style={{ color: '#475569' }}>
          Primary: {primary ? `${primary.title} (${primary.status})` : 'None uploaded'}
        </Text>
        <Text style={{ color: '#475569' }}>Open applications: {openApps.length}</Text>
      </Card>

      {!primary ? (
        <EmptyState
          title="Upload a resume"
          message="Add a resume to unlock matching, AI docs, and applications."
        />
      ) : null}

      <RowLink label="Profile" hint="Name, links, preferences" onPress={() => router.push('/profile')} />
      <RowLink label="Resume" hint="Upload and processing status" onPress={() => router.push('/resume')} />
      <RowLink label="Jobs" hint="Discover and browse roles" onPress={() => router.push('/jobs')} />
      <RowLink
        label="Applications"
        hint="Track drafts and submissions"
        onPress={() => router.push('/applications')}
      />
      <RowLink label="Settings" hint="API info and logout" onPress={() => router.push('/settings')} />
    </Screen>
  );
}
