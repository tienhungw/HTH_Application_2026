// ESLint (flat config): cấu hình Expo + Prettier + luật phụ thuộc giữa các thư mục.
// https://docs.expo.dev/guides/using-eslint/ · https://www.jsboundaries.dev/
const { defineConfig } = require('eslint/config');
const expoConfig = require('eslint-config-expo/flat');
const prettierRecommended = require('eslint-plugin-prettier/recommended');
const boundaries = require('eslint-plugin-boundaries');

// Thư viện chỉ được import ở đúng một chỗ (mục 4.4)
const RESTRICTED_MODULES = [
  { name: 'axios', message: 'Chỉ src/lib/api-client.ts được dùng axios.' },
  { name: '@stomp/stompjs', message: 'Chỉ src/lib/stomp.ts được mở WebSocket (STOMP).' },
  { name: '@maplibre/maplibre-react-native', message: 'Chỉ src/components/map/ được import MapLibre.' },
];
const restrictExcept = (...allowed) => ({
  'no-restricted-imports': ['error', { paths: RESTRICTED_MODULES.filter((m) => !allowed.includes(m.name)) }],
});

const LAYERS = ['components', 'lib', 'stores', 'constants', 'types', 'utils', 'hooks'];
const to = (...types) => types.map((type) => ({ to: { element: { type } } }));
const featureIndex = { to: { element: { type: 'feature', fileInternalPath: 'index.ts' } } };

module.exports = defineConfig([
  expoConfig,
  prettierRecommended,
  {
    ignores: ['dist/*', 'node_modules/*', 'android/*', 'coverage/*', '.expo/*', 'src/types/api/*', 'expo-env.d.ts'],
  },
  {
    files: ['src/**/*.{ts,tsx}'],
    plugins: { boundaries },
    settings: {
      'import/resolver': { typescript: { alwaysTryTypes: true, project: './tsconfig.json' }, node: true },
      'boundaries/include': ['src/**/*'],
      'boundaries/elements': [
        { type: 'app', pattern: 'src/app' },
        { type: 'feature', pattern: 'src/features/*', capture: ['feature'] },
        ...LAYERS.map((layer) => ({ type: layer, pattern: `src/${layer}` })),
      ],
      'boundaries/files': [
        // File "vỏ" của app: provider, gác điều hướng, thanh tab, màn lỗi / màn dev (không phải route nghiệp vụ)
        { pattern: ['src/app/**/_layout.tsx', 'src/app/+not-found.tsx', 'src/app/dev-ui.tsx'], category: 'shell' },
        { pattern: ['**/__tests__/**', '**/*.test.{ts,tsx}'], category: 'test' },
      ],
    },
    rules: {
      'boundaries/dependencies': [
        'error',
        {
          default: 'disallow',
          policies: [
            // 4.1: route chỉ import screen từ features/*/index.ts
            { from: { element: { type: 'app' } }, allow: [featureIndex] },
            // File vỏ của app (layout, +not-found, dev-ui): thêm provider, store, UI chung
            {
              from: { element: { type: 'app' }, file: { categories: 'shell' } },
              allow: [featureIndex, ...to('components', 'lib', 'stores', 'constants', 'types', 'utils', 'hooks')],
            },
            // 4.2: feature dùng tầng chung, chính nó, và feature khác CHỈ qua index.ts
            {
              from: { element: { type: 'feature' } },
              allow: [
                featureIndex,
                { to: { element: { type: 'feature', captured: { feature: '{{ from.element.captured.feature }}' } } } },
                ...to(...LAYERS),
              ],
            },
            // 4.3: components không import features / stores
            {
              from: { element: { type: 'components' } },
              allow: to('components', 'lib', 'constants', 'types', 'utils', 'hooks'),
            },
            {
              from: { element: { type: 'hooks' } },
              allow: to('hooks', 'lib', 'stores', 'constants', 'types', 'utils'),
            },
            { from: { element: { type: 'stores' } }, allow: to('stores', 'lib', 'constants', 'types', 'utils') },
            { from: { element: { type: 'lib' } }, allow: to('lib', 'constants', 'types', 'utils') },
            { from: { element: { type: 'utils' } }, allow: to('utils', 'lib', 'constants', 'types') },
            { from: { element: { type: 'constants' } }, allow: to('constants') },
            { from: { element: { type: 'types' } }, allow: to('types') },
            // Test được dùng mọi tầng để dựng tình huống
            { from: { file: { categories: 'test' } }, allow: to('app', 'feature', ...LAYERS) },
          ],
        },
      ],
      ...restrictExcept(),
      // axios.create, i18n.use... là cách dùng chuẩn của thư viện, không phải nhầm export
      'import/no-named-as-default-member': 'off',
    },
  },
  { files: ['src/lib/api-client.ts'], rules: restrictExcept('axios') },
  { files: ['src/lib/stomp.ts'], rules: restrictExcept('@stomp/stompjs') },
  { files: ['src/components/map/**'], rules: restrictExcept('@maplibre/maplibre-react-native') },
  {
    files: ['**/__tests__/**', '**/*.test.{ts,tsx}', 'jest/**'],
    languageOptions: { globals: { jest: 'readonly', describe: 'readonly', it: 'readonly', expect: 'readonly' } },
  },
]);
