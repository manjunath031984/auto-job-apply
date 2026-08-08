import { useRouter } from 'expo-router';
import { useCallback, useState } from 'react';
import { Text } from 'react-native';
import { useFocusEffect } from '@react-navigation/native';
import { EmptyState } from '../components/EmptyState';
import { ErrorState } from '../components/ErrorState';
import { LoadingState } from '../components/LoadingState';
import { Screen } from '../components/Screen';
import { Button, Card, Field, Label, RowLink, Subtitle, Title } from '../components/ui';
import { api } from '../lib/api';
import { toUserFacingError } from '../lib/network';
import type { DiscoveryRun, Job, Resume } from '../lib/types';

export default function JobsScreen() {
  const router = useRouter();
  const [loading, setLoading] = useState(true);
  const [discovering, setDiscovering] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [query, setQuery] = useState('');
  const [jobs, setJobs] = useState<Job[]>([]);
  const [run, setRun] = useState<DiscoveryRun | null>(null);
  const [resumes, setResumes] = useState<Resume[]>([]);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [page, resumeList] = await Promise.all([
        api.searchJobs({ page: 0, size: 30 }),
        api.listResumes(),
      ]);
      setJobs(page.content);
      setResumes(resumeList);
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

  async function discover() {
    setDiscovering(true);
    setError(null);
    try {
      const primary = resumes.find((r) => r.primary) ?? resumes[0];
      const result = await api.startDiscovery({
        resumeId: primary?.id,
        query: query.trim() || undefined,
        limit: 20,
      });
      setRun(result);
      await load();
    } catch (err) {
      setError(toUserFacingError(err));
    } finally {
      setDiscovering(false);
    }
  }

  if (loading) return <LoadingState message="Loading jobs…" />;
  if (error && jobs.length === 0) return <ErrorState message={error} onRetry={load} />;

  return (
    <Screen>
      <Title>Jobs</Title>
      <Subtitle>Browse saved jobs and run permitted discovery. Applications are never auto-submitted.</Subtitle>

      <Label>Discovery query</Label>
      <Field
        value={query}
        onChangeText={setQuery}
        placeholder="e.g. backend engineer remote"
      />
      <Button
        label={discovering ? 'Discovering…' : 'Run discovery'}
        onPress={discover}
        disabled={discovering}
      />

      {run ? (
        <Card>
          <Text style={{ fontWeight: '700' }}>Last discovery</Text>
          <Text style={{ color: '#475569' }}>
            Status {run.status} · discovered {run.discoveredCount} · matched {run.matchedCount}
          </Text>
          {run.reviewRequiredMessage ? (
            <Text style={{ color: '#0F766E' }}>{run.reviewRequiredMessage}</Text>
          ) : null}
          {run.autoSubmitDisabled ? (
            <Text style={{ color: '#64748B' }}>Auto-submit is disabled by design.</Text>
          ) : null}
          {(run.rankedJobs ?? []).slice(0, 5).map((rj) => (
            <RowLink
              key={rj.jobId}
              label={rj.title}
              hint={`${rj.company ?? 'Company'} · score ${rj.rankScore.toFixed(2)}`}
              onPress={() => router.push(`/job/${rj.jobId}`)}
            />
          ))}
        </Card>
      ) : null}

      {error ? <Text style={{ color: '#B91C1C' }}>{error}</Text> : null}

      <Title>Job list</Title>
      {jobs.length === 0 ? (
        <EmptyState message="No jobs yet. Run discovery or create jobs via the API." />
      ) : (
        jobs.map((job) => (
          <RowLink
            key={job.id}
            label={job.title}
            hint={[job.company, job.location, job.employmentType].filter(Boolean).join(' · ')}
            onPress={() => router.push(`/job/${job.id}`)}
          />
        ))
      )}
    </Screen>
  );
}
