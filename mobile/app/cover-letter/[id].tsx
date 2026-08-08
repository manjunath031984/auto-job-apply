import { useLocalSearchParams, useRouter } from 'expo-router';
import { useCallback, useState } from 'react';
import { Text } from 'react-native';
import { useFocusEffect } from '@react-navigation/native';
import { ErrorState } from '../../components/ErrorState';
import { LoadingState } from '../../components/LoadingState';
import { Screen } from '../../components/Screen';
import { Button, Card, Field, Label, Subtitle, Title } from '../../components/ui';
import { api } from '../../lib/api';
import { toUserFacingError } from '../../lib/network';
import type { CoverLetter } from '../../lib/types';

export default function CoverLetterScreen() {
  const { id, jobId, generatedResumeId, resumeId } = useLocalSearchParams<{
    id: string;
    jobId?: string;
    generatedResumeId?: string;
    resumeId?: string;
  }>();
  const router = useRouter();
  const [loading, setLoading] = useState(true);
  const [working, setWorking] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [letter, setLetter] = useState<CoverLetter | null>(null);
  const [notes, setNotes] = useState('Ready for human review');

  const load = useCallback(async () => {
    if (!id) return;
    setLoading(true);
    setError(null);
    try {
      setLetter(await api.getCoverLetter(id));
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

  async function createReviewDraft() {
    const effectiveJobId = typeof jobId === 'string' ? jobId : undefined;
    if (!effectiveJobId) {
      setError('Missing job context. Open cover letter from a job flow to create an application draft.');
      return;
    }
    setWorking(true);
    setError(null);
    try {
      const app = await api.createApplication({
        jobId: effectiveJobId,
        resumeId: typeof resumeId === 'string' ? resumeId : undefined,
        coverLetterId: id,
        generatedResumeId: typeof generatedResumeId === 'string' ? generatedResumeId : undefined,
        notes,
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

  if (loading) return <LoadingState message="Loading cover letter…" />;
  if (error && !letter) return <ErrorState message={error} onRetry={load} />;
  if (!letter) return <ErrorState message="Cover letter not found." onRetry={load} />;

  return (
    <Screen>
      <Title>{letter.title}</Title>
      <Subtitle>Review the letter, then create an application draft for explicit confirmation.</Subtitle>
      <Card>
        <Text style={{ color: '#334155', lineHeight: 21 }}>{letter.content}</Text>
      </Card>
      <Label>Application notes</Label>
      <Field value={notes} onChangeText={setNotes} />
      {error ? <Text style={{ color: '#B91C1C' }}>{error}</Text> : null}
      <Button
        label={working ? 'Creating draft…' : 'Create application for review'}
        onPress={createReviewDraft}
        disabled={working}
      />
      <Button label="Applications tracker" variant="secondary" onPress={() => router.push('/applications')} />
    </Screen>
  );
}
