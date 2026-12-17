import { StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { StatusPill, Tag, Text } from '@/components/ui';
import { radius, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { useLiveRun } from '@/stores/liveRun';

/**
 * Hàng trên E5 (Main.dc.html): pill trạng thái (U14: RUNNING lục "Đang chạy", PAUSED vàng "Đã tạm dừng"), tag
 * "Đang xem xét" khi integrityStatus = SUSPECTED, thanh thiết bị, dòng "Đang kết nối lại…" khi socket đứt.
 */
export function LiveHeader() {
  const { colors } = useTheme();
  const styles = createStyles(colors);

  const { t } = useTranslation();
  const status = useLiveRun((s) => s.status);
  const suspected = useLiveRun((s) => s.live?.integrityStatus === 'SUSPECTED');
  const reconnecting = useLiveRun((s) => s.connection === 'reconnecting');
  return (
    <View style={styles.wrap}>
      <View style={styles.row}>
        <View style={styles.left}>
          {status === 'PAUSED' ? (
            <StatusPill status="paused" label={t('run.live.paused')} testID="live-status-paused" />
          ) : (
            <StatusPill status="running" label={t('run.live.running')} testID="live-status-running" />
          )}
          {suspected ? <Tag label={t('run.live.reviewing')} tone="warn" testID="live-suspected" /> : null}
        </View>
        <DeviceLinkBar />
      </View>
      {reconnecting ? (
        <Text variant="caption" color={colors.warn} testID="live-reconnecting">
          {t('run.live.reconnecting')}
        </Text>
      ) : null}
    </View>
  );
}

/** Thiết bị: chấm xanh "Thiết bị đã kết nối" / chấm đỏ "Mất kết nối thiết bị" theo deviceConnected. */
export function DeviceLinkBar() {
  const { colors } = useTheme();
  const styles = createStyles(colors);

  const { t } = useTranslation();
  const connected = useLiveRun((s) => s.live?.deviceConnected !== false);
  return (
    <View
      style={[styles.device, { backgroundColor: connected ? colors.successSoft : colors.dangerSoft }]}
      accessibilityRole="text"
      testID={connected ? 'device-link-ok' : 'device-link-lost'}
    >
      <View style={[styles.dot, { backgroundColor: connected ? colors.online : colors.danger }]} />
      <Text variant="caption" weight="bold" color={connected ? colors.successText : colors.dangerText}>
        {connected ? t('run.live.deviceOk') : t('run.live.deviceLost')}
      </Text>
    </View>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    wrap: { paddingHorizontal: spacing.screen, paddingTop: spacing.sm, paddingBottom: spacing.sm, gap: spacing.xs },
    row: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: spacing.sm },
    left: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, flexShrink: 1 },
    device: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.xs + spacing.xxs,
      paddingVertical: spacing.xs + spacing.xxs,
      paddingHorizontal: spacing.sm + spacing.xxs,
      borderRadius: radius.pill,
    },
    dot: { width: 7, height: 7, borderRadius: radius.pill },
  });
