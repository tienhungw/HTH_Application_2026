import { Image, StyleSheet, View } from 'react-native';
import Svg, { Ellipse, Path, Rect } from 'react-native-svg';
import { colors, fonts, radius, sizes } from '@/constants/theme';
import { Text } from './Text';
import { useTheme } from '@/hooks/useTheme';

/**
 * Ảnh đại diện (F1, H1). Chưa đặt ảnh → ảnh mặc định hình người (nền xám nhạt, dáng người xám đậm).
 * online: chấm xanh online / xám offline ở góc dưới phải (APP_SPEC U2; không dùng đỏ). Không truyền thì không có chấm.
 */
const PALETTE = [
  { bg: colors.primarySoft, fg: colors.primaryDark },
  { bg: colors.orangeSoft, fg: colors.orangeText },
  { bg: colors.successSoft, fg: colors.successText },
  { bg: colors.purpleSoft, fg: colors.purpleText },
  { bg: colors.warnSoft, fg: colors.warnText },
] as const;

/** "Nguyễn Minh Anh" → "MA" (hai chữ cuối, theo cách gọi tên tiếng Việt). */
export function initialsOf(name: string | null | undefined): string {
  const words = (name ?? '').trim().split(/\s+/).filter(Boolean);
  if (words.length === 0) {
    return '?';
  }
  return words
    .slice(-2)
    .map((w) => w[0]!.toUpperCase())
    .join('');
}

export function colorOf(name: string | null | undefined): (typeof PALETTE)[number] {
  let hash = 0;
  for (const ch of name ?? '') {
    hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
  }
  return PALETTE[hash % PALETTE.length];
}

export type AvatarProps = {
  name: string | null | undefined;
  /** Ảnh đại diện (URL server hoặc URI trên máy); không có thì hiện chữ cái đầu. */
  uri?: string | null;
  size?: number;
  online?: boolean;
  /** person (mặc định): chưa có ảnh → hình người; initials: chữ cái đầu trên nền màu (logo CLB). */
  variant?: 'person' | 'initials';
  testID?: string;
};

export function Avatar({ name, uri, size = sizes.avatar, online, variant = 'person', testID }: AvatarProps) {
  const c = colorOf(name);
  const initials = variant === 'initials';
  const { colors: activeColors } = useTheme();
  const dot = Math.max(sizes.dot, Math.round(size * 0.26));
  return (
    <View style={{ width: size, height: size }} testID={testID} accessible accessibilityLabel={name ?? undefined}>
      <View style={[styles.circle, { width: size, height: size, backgroundColor: initials ? c.bg : DEFAULT_BG }]}>
        {uri ? (
          <Image
            source={{ uri }}
            style={[styles.image, { width: size, height: size }]}
            testID={testID ? `${testID}-image` : undefined}
          />
        ) : initials ? (
          <Text style={{ fontFamily: fonts.bold, fontSize: Math.round(size * 0.36), color: c.fg }}>
            {initialsOf(name)}
          </Text>
        ) : (
          <DefaultAvatar size={size} testID={testID ? `${testID}-default` : undefined} />
        )}
      </View>
      {online === undefined ? null : (
        <View
          testID={testID ? `${testID}-dot` : undefined}
          style={[
            styles.dot,
            {
              width: dot,
              height: dot,
              backgroundColor: online ? activeColors.online : activeColors.offline,
              borderColor: activeColors.surface,
            },
          ]}
        />
      )}
    </View>
  );
}

/** Ảnh mặc định: đầu (elip) và vai (khối bo tròn) xám trên nền xám nhạt, vẽ trong khung 100×100. */
export function DefaultAvatar({ size, testID }: { size: number; testID?: string }) {
  return (
    <Svg width={size} height={size} viewBox="0 0 100 100" testID={testID}>
      <Rect x={0} y={0} width={100} height={100} fill={DEFAULT_BG} />
      <Ellipse cx={50} cy={43.5} rx={15.7} ry={18} fill={DEFAULT_FG} />
      <Path d="M15.5 100 V87 C15.5 75 25 66.5 37 66.5 H63 C75 66.5 84.5 75 84.5 87 V100 Z" fill={DEFAULT_FG} />
    </Svg>
  );
}

const DEFAULT_BG = '#E3E4E8';
const DEFAULT_FG = '#6F7275';

const styles = StyleSheet.create({
  circle: { borderRadius: radius.pill, alignItems: 'center', justifyContent: 'center', overflow: 'hidden' },
  image: { borderRadius: radius.pill },
  dot: {
    position: 'absolute',
    right: 0,
    bottom: 0,
    borderRadius: radius.pill,
    borderWidth: 2,
  },
});
