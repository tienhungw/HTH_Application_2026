import { useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Icon, Tag, Text } from '@/components/ui';
import { radius, sizes, spacing } from '@/constants/theme';
import dayjs from '@/lib/dayjs';
import type { LatestTelemetry, MyDevice } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * Thiết bị đã ghép (D1-Device.dc.html, APP_SPEC D1):
 * - tên / mã, chấm Online (#22A05A) / Offline (#A8A49B) theo connectionStatus, "Lần cuối: x phút trước" (lastSeenAt);
 * - "Đang dùng chung — x/3 tài khoản" (pairedAccountCount / maxPairings);
 * - inUseByAnotherAccount → dòng cảnh báo "Đang được tài khoản khác sử dụng";
 * - "Chi tiết kỹ thuật" thu gọn mặc định (U1): GPS / nhịp tim sẵn sàng (GET /devices/me/latest), firmware, model.
 *   latest = null (6009) → "Chưa nhận dữ liệu từ thiết bị", không coi là lỗi.
 */
export type DeviceStatusCardProps = {
  device: MyDevice;
  latest: LatestTelemetry | null | undefined;
  /** Thời điểm hiện tại (để test và để "x phút trước" cập nhật theo nhịp làm mới). */
  now?: Date;
};

export function DeviceStatusCard({ device, latest, now }: DeviceStatusCardProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const [open, setOpen] = useState(false);
  const online = device.connectionStatus === 'ONLINE';
  const lastSeen = device.lastSeenAt ? dayjs(device.lastSeenAt).from(dayjs(now)) : null;

  return (
    <View style={styles.wrap}>
      <View style={styles.card} testID="device-status">
        <View style={styles.titleRow}>
          <Text variant="title" style={styles.flex} numberOfLines={1}>
            {device.name || device.deviceCode}
          </Text>
          <View style={styles.statusRow} testID={online ? 'device-online' : 'device-offline'}>
            <View style={[styles.dot, { backgroundColor: online ? colors.online : colors.offline }]} />
            <Text variant="label" color={colors.muted}>
              {online ? t('status.online') : t('status.offline')}
            </Text>
          </View>
        </View>
        {device.name ? <Text variant="caption">{device.deviceCode}</Text> : null}
        <Text variant="caption" testID="device-last-seen">
          {lastSeen ? t('device.status.lastSeen', { time: lastSeen }) : t('device.status.neverSeen')}
        </Text>
      </View>

      <View style={styles.row}>
        <Text variant="bodySm">{t('device.status.shared')}</Text>
        <Tag
          label={t('device.status.accounts', { count: device.pairedAccountCount, max: device.maxPairings })}
          tone="blue"
          testID="device-accounts"
        />
      </View>

      {device.inUseByAnotherAccount ? (
        <View style={styles.warn} testID="device-in-use">
          <Text variant="bodySm" weight="semibold" color={colors.warnText}>
            {t('device.status.inUseByOther')}
          </Text>
        </View>
      ) : null}

      <View style={styles.details}>
        <Pressable
          accessibilityRole="button"
          accessibilityState={{ expanded: open }}
          onPress={() => setOpen((v) => !v)}
          style={styles.summary}
          testID="device-details-toggle"
        >
          <Text variant="bodySm" color={colors.muted} style={styles.flex}>
            {t('device.status.details')}
          </Text>
          <Icon name={open ? 'back' : 'chevronDown'} size={sizes.iconSm} color={colors.muted} />
        </Pressable>
        {open ? (
          <View style={styles.detailBody} testID="device-details">
            <Text variant="label" weight="regular" color={colors.muted}>
              {t('device.status.code', { code: device.deviceCode })}
            </Text>
            {latest ? (
              <>
                <Text variant="label" weight="regular" color={colors.muted} testID="device-gps">
                  {latest.gpsReady ? t('device.status.gpsReady') : t('device.status.gpsNotReady')}
                </Text>
                <Text variant="label" weight="regular" color={colors.muted} testID="device-hr">
                  {latest.heartRateReady ? t('device.status.hrReady') : t('device.status.hrNotReady')}
                </Text>
              </>
            ) : (
              <Text variant="label" weight="regular" color={colors.muted} testID="device-no-data">
                {latest === null ? t('device.status.noData') : t('common.loading')}
              </Text>
            )}
            {device.firmwareVersion ? (
              <Text variant="label" weight="regular" color={colors.muted}>
                {t('device.status.firmware', { version: device.firmwareVersion })}
              </Text>
            ) : null}
            {device.model ? (
              <Text variant="label" weight="regular" color={colors.muted}>
                {t('device.status.model', { model: device.model })}
              </Text>
            ) : null}
          </View>
        ) : null}
      </View>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    wrap: { gap: spacing.md + spacing.xxs },
    card: { backgroundColor: colors.surface, borderRadius: radius.card, padding: spacing.lg, gap: spacing.xs },
    titleRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    flex: { flex: 1 },
    statusRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs + spacing.xxs },
    dot: { width: sizes.dot, height: sizes.dot, borderRadius: radius.pill },
    row: {
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'space-between',
      paddingVertical: spacing.md + spacing.xxs,
      paddingHorizontal: spacing.lg,
      borderRadius: radius.card,
      backgroundColor: colors.surface,
    },
    warn: {
      paddingVertical: spacing.md,
      paddingHorizontal: spacing.md + spacing.xxs,
      borderRadius: radius.card,
      backgroundColor: colors.warnSoft,
    },
    details: { borderRadius: radius.card, backgroundColor: colors.surface, paddingHorizontal: spacing.lg },
    summary: { minHeight: sizes.touch + spacing.xs, flexDirection: 'row', alignItems: 'center' },
    detailBody: { paddingBottom: spacing.md + spacing.xxs, gap: spacing.xs },
  });
}
