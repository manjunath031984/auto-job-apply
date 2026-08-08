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
import type { GeneratedResume, Resume } from '../../lib/types';

export default function AiResumeScreen() {
  const { id, jobId: jobIdParam, resumeId: resumeIdParam } = useLocalSearchParams<{
    id: string;
    jobId?: string;
    resumeId?: string;
  }>();
  const router = useRouter();
  const [loading, setLoading] = useState(true);
  const [working, setWorking] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [doc, setDoc] = useState<GeneratedResume | null>(null);
  const [resume, setResume] = useState<Resume | null>(null);

  const load = useCallback(async () => {
    if (!id) return;
    setLoading(true);
    setError(null);
    try {
      const [generated, resumes] = await Promise.all([
        api.getGeneratedResume(id),
        api.listResumes(),
      ]);
      setDoc(generated);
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

  async function generateCoverLetter() {
    const resumeId =
      (typeof resumeIdParam === 'string' && resumeIdParam) ||
      doc?.resumeId ||
      resume?.id;
    if (!resumeId) {
      setError('A source resume is required to generate a cover letter.');
      return;
    }

    setWorking(true);
    setError(null);
    try {
      let jobId = typeof jobIdParam === 'string' ? jobIdParam : undefined;
      let applicationId = doc?.applicationId ?? undefined;

      if (!jobId && applicationId) {
        const app = await api.getApplication(applicationId);
        jobId = app.jobId;
      }
      if (!jobId && doc) {
        const apps = await api.listApplications();
        const linked = apps.find((a) => a.generatedResumeId === doc.id);
        if (linked) {
          jobId = linked.jobId;
          applicationId = linked.id;
        }
      }
      if (!jobId) {
        setError('Missing job context. Generate the AI resume from a job screen first.');
        return;
      }

      const letter = await api.generateCoverLetter({
        jobId,
        resumeId,
        applicationId,
      });
      router.push({
        pathname: '/cover-letter/[id]',
        params: {
          id: letter.id,
          jobId,
          resumeId,
          generatedResumeId: doc?.id ?? id,
        },
      });
    } catch (err) {
      setError(toUserFacingError(err));
    } finally {
      setWorking(false);
    }
  }

  if (loading) return <LoadingState message="Loading AI resume…" />;
  if (error && !doc) return <ErrorState message={error} onRetry={load} />;
  if (!doc) return <ErrorState message="AI resume not found." onRetry={load} />;

  return (
    <Screen>
      <Title>{doc.title}</Title>
      <Subtitle>Review the customized resume before using it in an application.</Subtitle>
      <Card>
        <Text style={{ color: '#334155', lineHeight: 21 }}>{doc.content}</Text>
      </Card>
      {error ? <Text style={{ color: '#B91C1C' }}>{error}</Text> : null}
      <Button
        label={working ? 'Generating…' : 'Generate cover letter'}
        onPress={generateCoverLetter}
        disabled={working}
      />
      <Button
        label="Applications tracker"
        variant="secondary"
        onPress={() => router.push('/applications')}
      />
    </Screen>
  );
}
