import { useLocalSearchParams, useRouter } from 'expo-router';
import { useCallback, useState } from 'react';
import { Text } from 'react-native';
import { useFocusEffect } from '@react-navigation/native';
import { ErrorState } from '../../components/ErrorState';
import { LoadingState } from '../../components/LoadingState';
import { Screen } from '../../components/Screen';
import { Button, Card, Subtitle, Title } from '../../components/ui';
import { api } from '../../lib/api';
import { toUserFacingError } from '../../lib/network';
import type { Job, Resume } from '../../lib/types';

export default function JobDetailsScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const router = useRouter();
  const [loading, setLoading] = useState(true);
  const [working, setWorking] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [job, setJob] = useState<Job | null>(null);
  const [resume, setResume] = useState<Resume | null>(null);

  const load = useCallback(async () => {
    if (!id) return;
    setLoading(true);
    setError(null);
    try {
      const [j, resumes] = await Promise.all([api.getJob(id), api.listResumes()]);
      setJob(j);
      setResume(resumes.find((r) => r.primary) ?? resumes[0] ?? null);
    } catch (err) {
      setError(toUserFacingError(err));
    } finally {
      setLoading(false);
    }
  }, [id]);

  useFocusEffect(
    useCallback(() => {
      void load();
    }, [load])
  );

  async function startApplicationDraft() {
    if (!job) return;
    setWorking(true);
    setError(null);
    try {
      const app = await api.createApplication({
        jobId: job.id,
        resumeId: resume?.id,
        notes: 'Draft created from mobile job details',
      });
      await api.updateApplicationStatus(app.id, { status: 'READY_TO_APPLY' });
      const reviewed = await api.updateApplicationStatus(app.id, { status: 'USER_REVIEW' });
      router.push(`/application-review/${reviewed.id}`);
    } catch (err) {
      setError(toUserFacingError(err));
    } finally {
      setWorking(false);
    }
  }

  async function generateAiResume() {
    if (!job || !resume) {
      setError('Upload a resume before generating an AI resume.');
      return;
    }
    setWorking(true);
    setError(null);
    try {
      const doc = await api.customizeResume({ jobId: job.id, resumeId: resume.id });
      router.push({
        pathname: '/ai-resume/[id]',
        params: { id: doc.id, jobId: job.id, resumeId: resume.id },
      });
    } catch (err) {
      setError(toUserFacingError(err));
    } finally {
      setWorking(false);
    }
  }

  if (loading) return <LoadingState />;
  if (error && !job) return <ErrorState message={error} onRetry={load} />;
  if (!job) return <ErrorState message="Job not found." onRetry={load} />;

  return (
    <Screen>
      <Title>{job.title}</Title>
      <Subtitle>
        {[job.company, job.location, job.employmentType].filter(Boolean).join(' · ') || 'Job details'}
      </Subtitle>

      <Card>
        {job.skills?.length ? (
          <Text style={{ color: '#334155' }}>Skills: {job.skills.join(', ')}</Text>
        ) : null}
        {job.salaryMin != null || job.salaryMax != null ? (
          <Text style={{ color: '#334155' }}>
            Salary: {job.salaryMin ?? '?'} – {job.salaryMax ?? '?'} {job.salaryCurrency ?? ''}
          </Text>
        ) : null}
        {job.sourceUrl ? <Text style={{ color: '#0F766E' }}>{job.sourceUrl}</Text> : null}
        <Text style={{ color: '#475569', marginTop: 4 }}>
          {job.description?.trim() || 'No description provided.'}
        </Text>
      </Card>

      {error ? <Text style={{ color: '#B91C1C' }}>{error}</Text> : null}

      <Button
        label="Analyze match"
        onPress={() => router.push(`/match/${job.id}`)}
        disabled={working}
      />
      <Button
        label={working ? 'Working…' : 'Generate AI resume'}
        variant="secondary"
        onPress={generateAiResume}
        disabled={working}
      />
      <Button
        label="Prepare application (draft)"
        variant="secondary"
        onPress={startApplicationDraft}
        disabled={working}
      />
    </Screen>
  );
}
