import { useState } from 'react';
import { ActivityIndicator, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Button, Dialog, Header, Screen, Text, toast } from '@/components/ui';
import { spacing } from '@/constants/theme';
import { getErrorMessage } from '@/lib/errors';
import { deviceReadiness } from '../code';
import { DeviceCodeForm } from '../components/DeviceCodeForm';
import { DeviceReadyBanner } from '../components/DeviceReadyBanner';
import { DeviceStatusCard } from '../components/DeviceStatusCard';
import { useDeviceLatest, useMyDevice, useScreenPolling, useUnpairDevice } from '../hooks';
import { useTheme } from '@/hooks/useTheme';

/**
 * D1 Thiết bị (D1-Device.dc.html, APP_SPEC D1, U1). Vào từ Cá nhân (giai đoạn 9); tạm thời từ dev-ui.
 * - Chưa ghép (GET /devices/me = null): DeviceCodeForm (mã + quét QR).
 * - Đã ghép: khối "Thiết bị đã sẵn sàng / chưa được kết nối", DeviceStatusCard, nút "Gỡ kết nối thiết bị" (hỏi lại).
 * Màn đang mở và app ở foreground: làm mới /devices/me và /devices/me/latest 10 giây/lần.
 */
export function DeviceScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const active = useScreenPolling();
  const device = useMyDevice({ poll: active });
  const paired = !!device.data;
  const latest = useDeviceLatest({ poll: active && paired, enabled: paired });
  const unpair = useUnpairDevice();
  const [confirming, setConfirming] = useState(false);

  const onUnpair = async () => {
    setConfirming(false);
    try {
      await unpair.mutateAsync();
      toast.show(t('device.unpair.done'));
    } catch (e) {
      toast.error(getErrorMessage(e));
    }
  };

  let body;
  if (device.isPending) {
    body = (
      <View style={styles.center} testID="device-loading">
        <ActivityIndicator color={colors.primary} />
      </View>
    );
  } else if (device.isError && device.data === undefined) {
    body = (
      <View style={styles.center} testID="device-error">
        <Text variant="title" align="center">
          {t('device.loadError')}
        </Text>
        <Text variant="bodySm" color={colors.muted} align="center">
          {getErrorMessage(device.error)}
        </Text>
        <Button
          title={t('common.retry')}
          variant="secondary"
          onPress={() => void device.refetch()}
          testID="device-retry"
        />
      </View>
    );
  } else if (!device.data) {
    body = (
      <View style={styles.flex}>
        <Text variant="bodySm" color={colors.ink2} style={styles.intro}>
          {t('device.intro')}
        </Text>
        <DeviceCodeForm onPaired={() => toast.show(t('device.paired'))} />
      </View>
    );
  } else {
    body = (
      <View style={styles.paired}>
        <DeviceReadyBanner
          variant="hero"
          readiness={deviceReadiness(device.data, latest.data, latest.isPending && latest.fetchStatus !== 'idle')}
        />
        <DeviceStatusCard device={device.data} latest={latest.data} now={new Date(device.dataUpdatedAt)} />
        <View style={styles.flex} />
        <Button
          title={t('device.unpair.button')}
          variant="danger-outline"
          size="lg"
          loading={unpair.isPending}
          onPress={() => setConfirming(true)}
          testID="device-unpair"
        />
      </View>
    );
  }

  return (
    <Screen
      header={<Header title={t('device.title')} />}
      scroll
      edges={['top', 'bottom']}
      contentStyle={styles.content}
    >
      {body}
      <Dialog
        visible={confirming}
        title={t('device.unpair.confirmTitle')}
        message={t('device.unpair.confirmMessage')}
        confirmLabel={t('device.unpair.confirm')}
        confirmVariant="danger-outline"
        cancelLabel={t('common.cancel')}
        onConfirm={() => void onUnpair()}
        onCancel={() => setConfirming(false)}
        testID="device-unpair-dialog"
      />
    </Screen>
  );
}

function useStyles() {
  return StyleSheet.create({
    content: { paddingTop: spacing.xs, paddingBottom: spacing.xxl },
    flex: { flex: 1 },
    intro: { marginBottom: spacing.lg },
    center: { flex: 1, justifyContent: 'center', alignItems: 'stretch', gap: spacing.md },
    paired: { flex: 1, gap: spacing.md + spacing.xxs },
  });
}
