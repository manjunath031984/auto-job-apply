import * as DocumentPicker from 'expo-document-picker';
import { useCallback, useState } from 'react';
import { Platform, Text, View } from 'react-native';
import { useFocusEffect } from '@react-navigation/native';
import { EmptyState } from '../components/EmptyState';
import { ErrorState } from '../components/ErrorState';
import { LoadingState } from '../components/LoadingState';
import { Screen } from '../components/Screen';
import { Button, Card, Field, Label, Subtitle, Title } from '../components/ui';
import { api } from '../lib/api';
import { toUserFacingError } from '../lib/network';
import type { Resume } from '../lib/types';

type PickedFile = {
  uri: string;
  name: string;
  mimeType: string | null;
  size: number | null;
};

export default function ResumeScreen() {
  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [resumes, setResumes] = useState<Resume[]>([]);
  const [title, setTitle] = useState('');
  const [picked, setPicked] = useState<PickedFile | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setResumes(await api.listResumes());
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

  async function pickDocument() {
    setMessage(null);
    setError(null);
    try {
      const result = await DocumentPicker.getDocumentAsync({
        type: [
          'application/pdf',
          'application/msword',
          'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
          'text/plain',
        ],
        copyToCacheDirectory: true,
        multiple: false,
      });
      if (result.canceled || !result.assets?.length) {
        return;
      }
      const asset = result.assets[0];
      setPicked({
        uri: asset.uri,
        name: asset.name,
        mimeType: asset.mimeType ?? null,
        size: asset.size ?? null,
      });
      if (!title.trim()) {
        setTitle(asset.name.replace(/\.[^.]+$/, ''));
      }
    } catch (err) {
      setError(
        toUserFacingError(err) ||
          'Could not open the document picker. Check storage permissions and try again.'
      );
    }
  }

  async function upload() {
    if (!picked) {
      setError('Choose a resume file first.');
      return;
    }
    setUploading(true);
    setError(null);
    setMessage(null);
    try {
      const formData = new FormData();
      formData.append(
        'file',
        {
          uri: picked.uri,
          name: picked.name,
          type: picked.mimeType ?? 'application/octet-stream',
        } as unknown as Blob
      );
      if (title.trim()) {
        formData.append('title', title.trim());
      }
      formData.append('primary', 'true');
      const uploaded = await api.uploadResume(formData);
      setMessage(`Uploaded “${uploaded.title}” — status: ${uploaded.status}`);
      setPicked(null);
      await load();
    } catch (err) {
      setError(toUserFacingError(err));
    } finally {
      setUploading(false);
    }
  }

  async function reprocess(id: string) {
    setError(null);
    try {
      await api.reprocessResume(id);
      setMessage('Reprocess started.');
      await load();
    } catch (err) {
      setError(toUserFacingError(err));
    }
  }

  if (loading) return <LoadingState message="Loading resumes…" />;
  if (error && resumes.length === 0) return <ErrorState message={error} onRetry={load} />;

  return (
    <Screen>
      <Title>Resume</Title>
      <Subtitle>
        Upload a PDF/DOC/DOCX via the system document picker
        {Platform.OS === 'android' ? ' (Android Storage Access Framework)' : ''}. Processing status
        updates after upload.
      </Subtitle>

      <Label>Title (optional)</Label>
      <Field value={title} onChangeText={setTitle} placeholder="Primary resume" />

      <Button label="Choose file" onPress={pickDocument} variant="secondary" testID="resume-pick" />
      {picked ? (
        <Card>
          <Text style={{ fontWeight: '600' }}>{picked.name}</Text>
          <Text style={{ color: '#64748B' }}>
            {picked.mimeType ?? 'unknown type'}
            {picked.size != null ? ` · ${Math.round(picked.size / 1024)} KB` : ''}
          </Text>
        </Card>
      ) : null}
      <Button
        testID="resume-upload"
        label={uploading ? 'Uploading…' : 'Upload resume'}
        onPress={upload}
        disabled={uploading || !picked}
      />

      {error ? <Text style={{ color: '#B91C1C' }}>{error}</Text> : null}
      {message ? <Text style={{ color: '#0F766E' }}>{message}</Text> : null}

      <Title>Your resumes</Title>
      {resumes.length === 0 ? (
        <EmptyState message="No resumes yet. Upload one to get started." />
      ) : (
        resumes.map((resume) => (
          <Card key={resume.id}>
            <Text style={{ fontWeight: '700', color: '#0F172A' }}>
              {resume.title}
              {resume.primary ? ' · Primary' : ''}
            </Text>
            <Text style={{ color: '#475569' }}>Status: {resume.status}</Text>
            {resume.originalFilename ? (
              <Text style={{ color: '#64748B' }}>{resume.originalFilename}</Text>
            ) : null}
            {resume.failureReason ? (
              <Text style={{ color: '#B91C1C' }}>{resume.failureReason}</Text>
            ) : null}
            <View style={{ marginTop: 4 }}>
              <Button label="Reprocess" variant="secondary" onPress={() => reprocess(resume.id)} />
            </View>
          </Card>
        ))
      )}
    </Screen>
  );
}
