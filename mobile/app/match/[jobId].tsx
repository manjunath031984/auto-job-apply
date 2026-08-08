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
import type { Job, Match, Resume } from '../../lib/types';

function Score({ label, value }: { label: string; value: number | null | undefined }) {
  return (
    <Text style={{ color: '#334155' }}>
      {label}: {value == null ? 'n/a' : Number(value).toFixed(2)}
    </Text>
  );
}

export default function MatchScreen() {
  const { jobId } = useLocalSearchParams<{ jobId: string }>();
  const router = useRouter();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [match, setMatch] = useState<Match | null>(null);
  const [job, setJob] = useState<Job | null>(null);
  const [resume, setResume] = useState<Resume | null>(null);

  const load = useCallback(async () => {
    if (!jobId) return;
    setLoading(true);
    setError(null);
    try {
      const [j, resumes] = await Promise.all([api.getJob(jobId), api.listResumes()]);
      const primary = resumes.find((r) => r.primary) ?? resumes[0] ?? null;
      setJob(j);
      setResume(primary);
      if (!primary) {
        setError('Upload a resume before running match analysis.');
        setMatch(null);
        return;
      }
      const result = await api.createMatch({ jobId, resumeId: primary.id });
      setMatch(result);
    } catch (err) {
      setError(toUserFacingError(err));
    } finally {
      setLoading(false);
    }
  }, [jobId]);

  useFocusEffect(
    useCallback(() => {
      void load();
    }, [load])
  );

  async function continueToAiResume() {
    if (!job || !resume) return;
    try {
      const doc = await api.customizeResume({ jobId: job.id, resumeId: resume.id });
      router.push({
        pathname: '/ai-resume/[id]',
        params: { id: doc.id, jobId: job.id, resumeId: resume.id },
      });
    } catch (err) {
      setError(toUserFacingError(err));
    }
  }

  if (loading) return <LoadingState message="Scoring match…" />;
  if (error && !match) return <ErrorState message={error} onRetry={load} title="Match unavailable" />;

  return (
    <Screen>
      <Title>Match analysis</Title>
      <Subtitle>{job?.title ?? 'Job'} · {resume?.title ?? 'Resume'}</Subtitle>

      {match ? (
        <Card>
          <Score label="Overall" value={match.overallScore} />
          <Score label="Skills" value={match.skillScore} />
          <Score label="Experience" value={match.experienceMatch} />
          <Score label="Semantic" value={match.semanticScore} />
          <Text style={{ fontWeight: '700', marginTop: 6 }}>Recommendation</Text>
          <Text style={{ color: '#475569' }}>{match.recommendation ?? 'n/a'}</Text>
          <Text style={{ fontWeight: '700', marginTop: 6 }}>Matched skills</Text>
          <Text style={{ color: '#475569' }}>
            {(match.matchedSkills ?? []).join(', ') || 'None'}
          </Text>
          <Text style={{ fontWeight: '700', marginTop: 6 }}>Missing skills</Text>
          <Text style={{ color: '#475569' }}>
            {(match.missingSkills ?? []).join(', ') || 'None'}
          </Text>
          <Text style={{ fontWeight: '700', marginTop: 6 }}>Rationale</Text>
          <Text style={{ color: '#475569' }}>{match.rationale ?? 'n/a'}</Text>
        </Card>
      ) : null}

      {error ? <Text style={{ color: '#B91C1C' }}>{error}</Text> : null}

      <Button label="Generate AI resume" onPress={continueToAiResume} />
      <Button
        label="Back to job"
        variant="secondary"
        onPress={() => router.push(`/job/${jobId}`)}
      />
    </Screen>
  );
}
