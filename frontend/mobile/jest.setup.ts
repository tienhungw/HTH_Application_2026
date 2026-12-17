/**
 * Thiết lập chung cho Jest: biến môi trường tối thiểu (src/constants/config.ts kiểm tra lúc import) và SecureStore
 * trong bộ nhớ (module native không có trong Jest).
 */
process.env.EXPO_PUBLIC_API_URL = 'http://api.test';
process.env.EXPO_PUBLIC_WS_URL = 'ws://api.test';
process.env.EXPO_PUBLIC_MAP_STYLE_URL = 'https://tiles.test/style.json';
process.env.EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID = 'test-google-client';
process.env.EXPO_PUBLIC_FACEBOOK_APP_ID = '1234567890';
process.env.EXPO_PUBLIC_FACEBOOK_CLIENT_TOKEN = 'test-fb-token';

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
  };
});

// SDK native không có trong Jest: thay bằng bản giả tối thiểu (test cần hành vi riêng thì tự jest.mock lại)
jest.mock('@react-native-google-signin/google-signin', () => ({
  GoogleSignin: { configure: jest.fn(), hasPlayServices: jest.fn(), signIn: jest.fn(), signOut: jest.fn() },
  isCancelledResponse: jest.fn(() => false),
  isErrorWithCode: jest.fn(() => false),
  statusCodes: { SIGN_IN_CANCELLED: 'SIGN_IN_CANCELLED', IN_PROGRESS: 'IN_PROGRESS' },
}));
jest.mock('react-native-fbsdk-next', () => ({
  LoginManager: { logInWithPermissions: jest.fn(), logOut: jest.fn() },
  AccessToken: { getCurrentAccessToken: jest.fn() },
  Settings: { setAppID: jest.fn(), initializeSDK: jest.fn() },
}));
jest.mock('expo-camera', () => ({
  CameraView: () => null,
  useCameraPermissions: () => [{ granted: true, canAskAgain: true }, jest.fn()],
}));
// expo-audio: tin thoại (giai đoạn 7). Test ghi âm dùng recorder giả truyền qua prop.
jest.mock('expo-audio', () => ({
  RecordingPresets: { HIGH_QUALITY: {} },
  createAudioPlayer: jest.fn(() => ({
    play: jest.fn(),
    pause: jest.fn(),
    remove: jest.fn(),
    seekTo: jest.fn(async () => undefined),
    addListener: jest.fn(() => ({ remove: jest.fn() })),
    currentTime: 0,
    duration: 0,
  })),
  useAudioRecorder: jest.fn(() => ({
    prepareToRecordAsync: jest.fn(async () => undefined),
    record: jest.fn(),
    stop: jest.fn(async () => undefined),
    uri: 'file:///voice.m4a',
  })),
  requestRecordingPermissionsAsync: jest.fn(async () => ({ granted: true })),
  setAudioModeAsync: jest.fn(async () => undefined),
}));
jest.mock('expo-haptics', () => ({
  notificationAsync: jest.fn(async () => undefined),
  impactAsync: jest.fn(async () => undefined),
  NotificationFeedbackType: { Success: 'success', Warning: 'warning', Error: 'error' },
  ImpactFeedbackStyle: { Light: 'light', Medium: 'medium', Heavy: 'heavy' },
}));
jest.mock('expo-image-picker', () => ({
  launchImageLibraryAsync: jest.fn(async () => ({ canceled: true, assets: null })),
}));
jest.mock(
  'react-native-safe-area-context',
  () => jest.requireActual('react-native-safe-area-context/jest/mock').default,
);

// MapLibre (native): bản giả dựng cây View để test bố cục; Camera có fitBounds / flyTo giả
jest.mock('@maplibre/maplibre-react-native', () => {
  const React = jest.requireActual<typeof import('react')>('react');
  const { View } = jest.requireActual<typeof import('react-native')>('react-native');
  const passthrough = (name: string) => {
    function MockMapNode({ children, testID }: { children?: React.ReactNode; testID?: string }) {
      return React.createElement(View, { testID: testID ?? `maplibre-${name}` }, children);
    }
    return MockMapNode;
  };
  const Camera = React.forwardRef(function MockCamera(_props: object, ref: React.Ref<unknown>) {
    React.useImperativeHandle(ref, () => ({
      fitBounds: jest.fn(),
      flyTo: jest.fn(),
      easeTo: jest.fn(),
      jumpTo: jest.fn(),
    }));
    return null;
  });
  return {
    Map: passthrough('map'),
    Camera,
    GeoJSONSource: passthrough('source'),
    Layer: () => null,
    ViewAnnotation: passthrough('annotation'),
    NativeUserLocation: () => null,
  };
});
jest.mock('expo-location', () => ({
  Accuracy: { High: 4, Balanced: 3 },
  requestForegroundPermissionsAsync: jest.fn(async () => ({ granted: true })),
  getCurrentPositionAsync: jest.fn(async () => ({ coords: { latitude: 20.98, longitude: 105.75 } })),
  getLastKnownPositionAsync: jest.fn(async () => null),
}));
jest.mock('expo-keep-awake', () => ({
  useKeepAwake: jest.fn(),
  activateKeepAwakeAsync: jest.fn(),
  deactivateKeepAwake: jest.fn(),
}));
jest.mock('expo-notifications', () => ({
  AndroidImportance: { HIGH: 6, MAX: 7 },
  setNotificationHandler: jest.fn(),
  setNotificationChannelAsync: jest.fn(async () => null),
  getPermissionsAsync: jest.fn(async () => ({ granted: false })),
  requestPermissionsAsync: jest.fn(async () => ({ granted: false })),
  getExpoPushTokenAsync: jest.fn(async () => ({ data: 'ExponentPushToken[test]' })),
  getLastNotificationResponse: jest.fn(() => null),
  addNotificationResponseReceivedListener: jest.fn(() => ({ remove: jest.fn() })),
}));
