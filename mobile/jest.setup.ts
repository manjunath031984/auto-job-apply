import '@testing-library/react-native/matchers';

// RNTL / React 19 act environment
(globalThis as typeof globalThis & { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT =
  true;

jest.mock('react-native-safe-area-context', () => {
  const React = require('react');
  const { View } = require('react-native');
  return {
    SafeAreaProvider: ({ children }: { children: React.ReactNode }) => children,
    SafeAreaView: ({ children, ...props }: { children: React.ReactNode }) =>
      React.createElement(View, props, children),
    useSafeAreaInsets: () => ({ top: 0, right: 0, bottom: 0, left: 0 }),
  };
});

jest.mock('expo-secure-store', () => {
  const store = new Map<string, string>();
  return {
    getItemAsync: jest.fn(async (key: string) => store.get(key) ?? null),
    setItemAsync: jest.fn(async (key: string, value: string) => {
      store.set(key, value);
    }),
    deleteItemAsync: jest.fn(async (key: string) => {
      store.delete(key);
    }),
    __store: store,
  };
});

jest.mock('expo-router', () => {
  const React = require('react');
  return {
    Stack: Object.assign(
      ({ children }: { children?: React.ReactNode }) => React.createElement(React.Fragment, null, children),
      { Screen: () => null }
    ),
    Redirect: ({ href }: { href: string }) =>
      React.createElement('Text', { testID: 'redirect' }, `redirect:${href}`),
    useRouter: () => ({
      push: jest.fn(),
      replace: jest.fn(),
      back: jest.fn(),
    }),
    useSegments: () => [],
    useLocalSearchParams: () => ({}),
    router: {
      push: jest.fn(),
      replace: jest.fn(),
      back: jest.fn(),
    },
  };
});

jest.mock('@react-navigation/native', () => ({
  useFocusEffect: (cb: () => void | (() => void)) => {
    const React = require('react');
    React.useEffect(() => {
      const cleanup = cb();
      return typeof cleanup === 'function' ? cleanup : undefined;
    }, [cb]);
  },
  ThemeProvider: ({ children }: { children: React.ReactNode }) => children,
  NavigationContainer: ({ children }: { children: React.ReactNode }) => children,
}));

beforeEach(() => {
  const secureStore = require('expo-secure-store');
  secureStore.__store.clear();
  jest.clearAllMocks();
});
