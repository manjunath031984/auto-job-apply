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
import { toUserFacingError } from '../lib/network';
import type { Application } from '../lib/types';

export default function ApplicationsScreen() {
  const router = useRouter();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [applications, setApplications] = useState<Application[]>([]);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setApplications(await api.listApplications());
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

  if (loading) return <LoadingState message="Loading applications…" />;
  if (error) return <ErrorState message={error} onRetry={load} />;

  return (
    <Screen>
      <Title>Applications</Title>
      <Subtitle>Track drafts, reviews, and submissions. Submit only from the review screen.</Subtitle>

      {applications.length === 0 ? (
        <EmptyState message="No applications yet. Prepare one from a job details screen." />
      ) : (
        applications.map((app) => (
          <Card key={app.id}>
            <Text style={{ fontWeight: '700', color: '#0F172A' }}>Status: {app.status}</Text>
            <Text style={{ color: '#64748B' }}>Job: {app.jobId}</Text>
            {app.submittedAt ? (
              <Text style={{ color: '#64748B' }}>Submitted: {app.submittedAt}</Text>
            ) : (
              <Text style={{ color: '#64748B' }}>Not submitted</Text>
            )}
            <RowLink
              label={app.status === 'SUBMITTED' ? 'View application' : 'Review / submit'}
              hint="Opens application review"
              onPress={() => router.push(`/application-review/${app.id}`)}
            />
            {app.generatedResumeId ? (
              <RowLink
                label="AI resume"
                onPress={() => router.push(`/ai-resume/${app.generatedResumeId}`)}
              />
            ) : null}
            {app.coverLetterId ? (
              <RowLink
                label="Cover letter"
                onPress={() => router.push(`/cover-letter/${app.coverLetterId}`)}
              />
            ) : null}
          </Card>
        ))
      )}
    </Screen>
  );
}
