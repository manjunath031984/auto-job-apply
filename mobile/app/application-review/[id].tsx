import { useLocalSearchParams, useRouter } from 'expo-router';
import { useCallback, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { useFocusEffect } from '@react-navigation/native';
import { ErrorState } from '../../components/ErrorState';
import { LoadingState } from '../../components/LoadingState';
import { Screen } from '../../components/Screen';
import { Button, Card, Subtitle, Title } from '../../components/ui';
import { api } from '../../lib/api';
import { toUserFacingError } from '../../lib/network';
import type { Application, Job } from '../../lib/types';

export default function ApplicationReviewScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const router = useRouter();
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [application, setApplication] = useState<Application | null>(null);
  const [job, setJob] = useState<Job | null>(null);
  const [confirmed, setConfirmed] = useState(false);

  const load = useCallback(async () => {
    if (!id) return;
    setLoading(true);
    setError(null);
    try {
      const app = await api.getApplication(id);
      setApplication(app);
      setJob(await api.getJob(app.jobId));
      setConfirmed(false);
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

  async function ensureUserReview() {
    if (!application) return application;
    if (application.status === 'USER_REVIEW' || application.status === 'SUBMITTED') {
      return application;
    }
    if (application.status === 'SAVED') {
      await api.updateApplicationStatus(application.id, { status: 'READY_TO_APPLY' });
    }
    return api.updateApplicationStatus(application.id, { status: 'USER_REVIEW' });
  }

  async function submitApplication() {
    if (!application) return;
    if (!confirmed) {
      setError('Confirm that you reviewed this application before submitting.');
      return;
    }
    setSubmitting(true);
    setError(null);
    setMessage(null);
    try {
      await ensureUserReview();
      // Never auto-submit: confirmSubmit must be true
      const updated = await api.updateApplicationStatus(application.id, {
        status: 'SUBMITTED',
        confirmSubmit: true,
        note: 'Explicit mobile user confirmation',
      });
      setApplication(updated);
      setMessage('Application submitted.');
    } catch (err) {
      setError(toUserFacingError(err));
    } finally {
      setSubmitting(false);
    }
  }

  if (loading) return <LoadingState message="Loading application…" />;
  if (error && !application) return <ErrorState message={error} onRetry={load} />;
  if (!application) return <ErrorState message="Application not found." onRetry={load} />;

  const alreadySubmitted = application.status === 'SUBMITTED';

  return (
    <Screen>
      <Title>Review before submit</Title>
      <Subtitle>
        Applications are never auto-submitted. You must confirm, then we send confirmSubmit=true.
      </Subtitle>

      <Card>
        <Text style={styles.label}>Job</Text>
        <Text style={styles.value}>{job?.title ?? application.jobId}</Text>
        <Text style={styles.meta}>{job?.company ?? ''}</Text>
        <Text style={styles.label}>Status</Text>
        <Text testID="application-status" style={styles.value}>
          {application.status}
        </Text>
        <Text style={styles.label}>Resume</Text>
        <Text style={styles.value}>{application.resumeId ?? '—'}</Text>
        <Text style={styles.label}>AI resume</Text>
        <Text style={styles.value}>{application.generatedResumeId ?? '—'}</Text>
        <Text style={styles.label}>Cover letter</Text>
        <Text style={styles.value}>{application.coverLetterId ?? '—'}</Text>
        <Text style={styles.label}>Notes</Text>
        <Text style={styles.value}>{application.notes ?? '—'}</Text>
      </Card>

      {!alreadySubmitted ? (
        <Pressable
          testID="confirm-submit-checkbox"
          accessibilityRole="checkbox"
          accessibilityState={{ checked: confirmed }}
          onPress={() => setConfirmed((v) => !v)}
          style={styles.confirmRow}
        >
          <View style={[styles.checkbox, confirmed && styles.checkboxChecked]}>
            {confirmed ? <Text style={styles.checkMark}>✓</Text> : null}
          </View>
          <Text style={styles.confirmText}>
            I reviewed this application and explicitly confirm submission.
          </Text>
        </Pressable>
      ) : null}

      {error ? (
        <Text testID="review-error" style={styles.error}>
          {error}
        </Text>
      ) : null}
      {message ? (
        <Text testID="review-success" style={styles.success}>
          {message}
        </Text>
      ) : null}

      <Button
        testID="submit-application"
        label={
          alreadySubmitted
            ? 'Already submitted'
            : submitting
              ? 'Submitting…'
              : 'Submit application'
        }
        onPress={submitApplication}
        disabled={submitting || alreadySubmitted || !confirmed}
      />
      <Button
        label="Back to applications"
        variant="secondary"
        onPress={() => router.push('/applications')}
      />
    </Screen>
  );
}

const styles = StyleSheet.create({
  label: {
    marginTop: 6,
    fontSize: 12,
    fontWeight: '700',
    color: '#64748B',
    textTransform: 'uppercase',
  },
  value: {
    fontSize: 15,
    color: '#0F172A',
  },
  meta: {
    color: '#64748B',
  },
  confirmRow: {
    flexDirection: 'row',
    gap: 10,
    alignItems: 'flex-start',
    paddingVertical: 4,
  },
  checkbox: {
    width: 22,
    height: 22,
    borderRadius: 6,
    borderWidth: 1.5,
    borderColor: '#0F766E',
    alignItems: 'center',
    justifyContent: 'center',
    marginTop: 2,
  },
  checkboxChecked: {
    backgroundColor: '#0F766E',
  },
  checkMark: {
    color: '#FFFFFF',
    fontWeight: '800',
    fontSize: 14,
  },
  confirmText: {
    flex: 1,
    color: '#334155',
    lineHeight: 20,
  },
  error: { color: '#B91C1C' },
  success: { color: '#0F766E' },
});
