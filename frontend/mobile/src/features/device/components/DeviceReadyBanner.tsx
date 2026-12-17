import { ActivityIndicator, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Icon, Text } from '@/components/ui';
import { radius, sizes, spacing } from '@/constants/theme';
import type { DeviceReadiness } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * Trạng thái thiết bị gọn (U1): CHỈ 2 câu "Thiết bị đã sẵn sàng" (xanh) / "Thiết bị chưa được kết nối" (đỏ).
 * Không hiện mã, GPS, nhịp tim. Đang tải: khung trống cùng kích thước (không chữ, không giật bố cục).
 * - compact (C1, E1, H1): dòng có chấm màu (D1-Device.dc.html "Khi có sự cố").
 * - hero (D1): khối lớn xanh có dấu ✓ / khối đỏ.
 */
export type DeviceReadyBannerProps = {
  readiness: DeviceReadiness;
  variant?: 'compact' | 'hero';
  testID?: string;
};

const HERO_ICON = 52; // D1

export function DeviceReadyBanner({ readiness, variant = 'compact', testID = 'device-ready' }: DeviceReadyBannerProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  if (readiness === 'loading') {
    return (
      <View style={[variant === 'hero' ? styles.hero : styles.compact, styles.loading]} testID={`${testID}-loading`}>
        <ActivityIndicator color={colors.muted} />
      </View>
    );
  }
  const ready = readiness === 'ready';
  const title = ready ? t('device.ready.ready') : t('device.ready.notConnected');

  if (variant === 'hero') {
    return (
      <View
        style={[styles.hero, { backgroundColor: ready ? colors.success : colors.dangerSoft }]}
        accessibilityRole="summary"
        testID={`${testID}-${readiness}`}
      >
        {ready ? (
          <View style={styles.heroIcon}>
            <Icon name="check" size={sizes.icon + 4} color={colors.white} />
          </View>
        ) : null}
        <Text variant="h2" color={ready ? colors.white : colors.dangerText}>
          {title}
        </Text>
        <Text variant="bodySm" color={ready ? colors.white : colors.dangerText} style={styles.heroSub}>
          {ready ? t('device.ready.readyHint') : t('device.ready.notConnectedHint')}
        </Text>
      </View>
    );
  }

  return (
    <View
      style={[styles.compact, { backgroundColor: ready ? colors.successSoft : colors.dangerSoft }]}
      accessibilityRole="summary"
      testID={`${testID}-${readiness}`}
    >
      <View style={[styles.dot, { backgroundColor: ready ? colors.online : colors.danger }]} />
      <Text variant="bodySm" weight="semibold" color={ready ? colors.successText : colors.dangerText}>
        {title}
      </Text>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    compact: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm + spacing.xxs,
      paddingVertical: spacing.md,
      paddingHorizontal: spacing.md + spacing.xxs,
      borderRadius: radius.card,
      minHeight: sizes.touch + spacing.xs,
    },
    loading: { backgroundColor: colors.chip, justifyContent: 'center' },
    dot: { width: sizes.dot, height: sizes.dot, borderRadius: radius.pill },
    hero: {
      borderRadius: spacing.xl,
      paddingVertical: spacing.xxl - 2,
      paddingHorizontal: spacing.xl,
      gap: spacing.sm,
    },
    heroIcon: {
      width: HERO_ICON,
      height: HERO_ICON,
      borderRadius: radius.pill,
      backgroundColor: colors.onDarkSoft,
      alignItems: 'center',
      justifyContent: 'center',
    },
    heroSub: { opacity: 0.92 },
  });
}
