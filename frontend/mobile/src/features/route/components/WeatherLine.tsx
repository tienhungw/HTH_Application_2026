import { StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Tag, Text } from '@/components/ui';
import { sizes, spacing } from '@/constants/theme';
import { weatherSummary } from '../scores';
import type { WeatherSnapshot } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * Thời tiết gọn (E1 dòng "Thời tiết", E3 dải dưới bản đồ, E4): "24°C · Trời quang · Không khí tốt (AQI 2)".
 * AQI ≥ 4 → tag cam; mưa > 0 → "Mưa 1,2 mm"; isDark → banner "Trời tối, nên chạy nơi có đèn" (showDark).
 * source = UNAVAILABLE → không hiện gì.
 */
export type WeatherLineProps = {
  weather: WeatherSnapshot | null | undefined;
  variant?: 'row' | 'strip';
  showDark?: boolean;
  testID?: string;
};

export function WeatherLine({ weather, variant = 'row', showDark = false, testID = 'weather' }: WeatherLineProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const w = weatherSummary(weather);
  if (!w) {
    return null;
  }
  const aqiText =
    w.aqi !== null ? t('route.weather.aqi', { label: t(`route.weather.aqiLevel.${w.aqi}`), aqi: w.aqi }) : null;
  const parts = [w.description, w.rain ? t('route.weather.rain', { mm: w.rain }) : null].filter(Boolean);

  const content = (
    <View style={styles.line}>
      {w.temperature ? (
        <Text variant="label" weight="semibold">
          {w.temperature}
        </Text>
      ) : null}
      {parts.length > 0 ? (
        <Text variant="label" weight="regular" color={colors.muted} style={styles.shrink} numberOfLines={1}>
          {parts.join(' · ')}
        </Text>
      ) : null}
      {aqiText ? (
        w.aqiWarn ? (
          <Tag label={aqiText} tone="orange" testID={`${testID}-aqi-warn`} />
        ) : (
          <Text variant="label" weight="regular" color={colors.muted}>
            {aqiText}
          </Text>
        )
      ) : null}
    </View>
  );

  return (
    <View testID={testID}>
      {variant === 'strip' ? <View style={styles.strip}>{content}</View> : content}
      {showDark && w.isDark ? (
        <View style={styles.dark} accessibilityRole="alert" testID={`${testID}-dark`}>
          <Text variant="label" color={colors.warnText}>
            {t('route.weather.dark')}
          </Text>
        </View>
      ) : null}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    line: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, flexWrap: 'wrap' },
    shrink: { flexShrink: 1 },
    strip: {
      paddingVertical: spacing.sm + spacing.xxs,
      paddingHorizontal: spacing.screen,
      backgroundColor: colors.surface,
      borderBottomWidth: sizes.border,
      borderBottomColor: colors.line,
    },
    dark: {
      borderLeftWidth: 4,
      borderLeftColor: colors.warn,
      backgroundColor: colors.warnSoft,
      paddingVertical: spacing.sm + spacing.xxs,
      paddingHorizontal: spacing.md,
    },
  });
}
