import { Redirect } from 'expo-router';
import { LoadingState } from '../components/LoadingState';
import { useAuth } from '../lib/AuthContext';

export default function Index() {
  const { token, loading } = useAuth();

  if (loading) {
    return <LoadingState message="Starting…" />;
  }

  return <Redirect href={token ? '/dashboard' : '/login'} />;
}
