import { ActivityIndicator, ScrollView, StyleSheet, View, useWindowDimensions } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Button, Sheet, Tag, Text, toast, type TagTone } from '@/components/ui';
import { sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage } from '@/lib/errors';
import { formatTime } from '@/utils/format';
import { useMySosAlerts, useResolveSos } from '../hooks';
import type { SosAlert } from '../types';

/**
 * SOS của tôi (APP_SPEC I1 phần "Của tôi", dạng Sheet, không có route riêng). GET /sos/alerts (mới nhất trước):
 * cảnh báo đang mở và kết quả gửi tới từng người (SMS: số đã che; PUSH: tên bạn bè).
 * "Tôi đã an toàn" → POST /sos/alerts/{id}/resolve → onResolved (ẩn banner) + toast.
 * sosId: cảnh báo vừa gửi (từ POST /runs/sos hoặc sự kiện SOS_SENT); không có thì lấy cảnh báo chưa đóng mới nhất.
 * Có sosId mà chưa thấy cảnh báo / chưa có kết quả gửi thì gọi lại mỗi 2 giây (useMySosAlerts).
 */
export type SosSheetProps = {
  visible: boolean;
  sosId?: string | null;
  onClose: () => void;
  onResolved?: () => void;
};

const DELIVERY_TONE: Record<string, TagTone> = { SENT: 'green', FAILED: 'danger', SKIPPED: 'gray' };

function pickAlert(items: SosAlert[], sosId: string | null | undefined): SosAlert | null {
  return (sosId ? items.find((a) => a.id === sosId) : undefined) ?? items.find((a) => a.status !== 'RESOLVED') ?? null;
}

export function SosSheet({ visible, sosId, onClose, onResolved }: SosSheetProps) {
  const { colors } = useTheme();
  const styles = createStyles(colors);

  const { t } = useTranslation();
  const { height } = useWindowDimensions();
  const alerts = useMySosAlerts(visible, sosId);
  const resolve = useResolveSos();
  const alert = pickAlert(alerts.data?.items ?? [], sosId);
  const deliveries = (alert?.deliveries ?? []).filter((d) => !d.followUp);

  const onSafe = async () => {
    if (!alert?.id) {
      onResolved?.();
      onClose();
      return;
    }
    try {
      await resolve.mutateAsync(alert.id);
      toast.show(t('run.sos.resolved'));
      onResolved?.();
      onClose();
    } catch (e) {
      toast.error(getErrorMessage(e));
    }
  };

  return (
    <Sheet visible={visible} onClose={onClose} title={t('run.sos.sheetTitle')} testID="sos-sheet">
      {alerts.isPending ? (
        <ActivityIndicator color={colors.primary} />
      ) : alert ? (
        <ScrollView style={{ maxHeight: height * 0.45 }} contentContainerStyle={styles.list}>
          <Text variant="caption">
            {t('run.sos.sentAt', { time: formatTime(alert.triggeredAt) })}
            {alert.status === 'RESOLVED' ? ` · ${t('run.sos.alreadyResolved')}` : ''}
          </Text>
          {deliveries.length === 0 ? <Text variant="bodySm">{t('run.sos.noDeliveries')}</Text> : null}
          {deliveries.map((d, i) => (
            <View key={`${d.recipient ?? ''}-${i}`} style={styles.row} testID={`sos-delivery-${i}`}>
              <View style={styles.flex}>
                <Text variant="bodySm" weight="medium">
                  {d.recipient ?? '—'}
                </Text>
                <Text variant="caption">{t(`run.sos.channel.${d.channel ?? 'SMS'}`)}</Text>
              </View>
              <Tag
                label={t(`run.sos.delivery.${d.status ?? 'SENT'}`)}
                tone={DELIVERY_TONE[d.status ?? 'SENT'] ?? 'gray'}
              />
            </View>
          ))}
        </ScrollView>
      ) : (
        // Vừa gửi mà Social chưa tạo cảnh báo (Kafka): đang gửi, không phải "không có SOS"
        <Text variant="bodySm">{sosId ? t('run.sos.noDeliveries') : t('run.sos.none')}</Text>
      )}
      <Button
        title={t('run.sos.safe')}
        size="lg"
        loading={resolve.isPending}
        onPress={() => void onSafe()}
        testID="sos-sheet-safe"
      />
    </Sheet>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    list: { gap: spacing.sm, paddingBottom: spacing.md },
    row: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      paddingVertical: spacing.sm,
      borderBottomWidth: sizes.border,
      borderBottomColor: colors.line,
    },
    flex: { flex: 1 },
  });
