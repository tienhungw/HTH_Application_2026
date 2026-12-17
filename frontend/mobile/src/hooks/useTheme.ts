import { useColorScheme } from 'react-native';
import { colors } from '@/constants/theme';
import { useSettings } from '@/stores/settings';

const darkColors = {
  ...colors,
  primary: '#9DB6FF',
  primaryDark: '#C5D3FF',
  primarySoft: '#26375F',
  ink: '#F4F3EF',
  ink2: '#D8D6D0',
  muted: '#B6B3AC',
  paper: '#121417',
  surface: '#1D2025',
  line: '#383B40',
  inputBorder: '#555960',
  disabledBg: '#303339',
  disabledText: '#A5A7AB',
  chip: '#303339',
  success: '#62CF8C',
  successSoft: '#203A2B',
  successText: '#A4E8BC',
  gold: '#F5B841',
  warnSoft: '#3C3020',
  warnText: '#FFD38A',
  danger: '#FF796E',
  dangerSoft: '#402624',
  dangerText: '#FFB2AB',
  orangeSoft: '#422C20',
  orangeText: '#FFC19A',
  purpleSoft: '#322849',
  purpleText: '#D0B6FF',
} as const;

export function useTheme() {
  const mode = useSettings((state) => state.themeMode);
  const system = useColorScheme();
  const isDark = mode === 'dark' || (mode === 'system' && system === 'dark');
  return { mode, isDark, colors: isDark ? darkColors : colors };
}

export { darkColors };
