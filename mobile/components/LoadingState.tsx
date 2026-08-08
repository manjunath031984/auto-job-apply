import { ActivityIndicator, StyleSheet, Text, View } from 'react-native';

type Props = {
  message?: string;
};

export function LoadingState({ message = 'Loading…' }: Props) {
  return (
    <View style={styles.container} accessibilityLabel="loading">
      <ActivityIndicator size="large" color="#0F766E" />
      <Text style={styles.text}>{message}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    padding: 24,
    gap: 12,
    backgroundColor: '#F8FAFC',
  },
  text: {
    color: '#334155',
    fontSize: 15,
    textAlign: 'center',
  },
});
