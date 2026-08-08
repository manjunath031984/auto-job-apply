import { StyleSheet, Text, View } from 'react-native';

type Props = {
  title?: string;
  message: string;
};

export function EmptyState({ title = 'Nothing here yet', message }: Props) {
  return (
    <View style={styles.container} accessibilityLabel="empty">
      <Text style={styles.title}>{title}</Text>
      <Text style={styles.message}>{message}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    padding: 24,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
  },
  title: {
    fontSize: 17,
    fontWeight: '700',
    color: '#0F172A',
  },
  message: {
    fontSize: 14,
    color: '#64748B',
    textAlign: 'center',
    lineHeight: 20,
  },
});
