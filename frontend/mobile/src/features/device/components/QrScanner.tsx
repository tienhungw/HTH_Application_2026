import { useRef, useState } from 'react';
import { Linking, Modal, Pressable, StyleSheet, View } from 'react-native';
import { CameraView, useCameraPermissions, type BarcodeScanningResult } from 'expo-camera';
import { NotificationFeedbackType, notificationAsync } from 'expo-haptics';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useTranslation } from 'react-i18next';
import { Button, Icon, Text } from '@/components/ui';
import { radius, sizes, spacing } from '@/constants/theme';
import { isValidDeviceCode, normalizeDeviceCode } from '../code';
import { useTheme } from '@/hooks/useTheme';

/**
 * Quét QR mã thiết bị (expo-camera, D17): QR chứa đúng mã hth-<MAC>. Quét được mã hợp lệ → rung nhẹ (expo-haptics) và
 * trả mã đã chuẩn hóa. Chưa có quyền camera → xin quyền; đã từ chối hẳn → hướng dẫn mở Cài đặt.
 */
export type QrScannerProps = {
  visible: boolean;
  onClose: () => void;
  onScanned: (code: string) => void;
};

const FRAME_SIZE = 240;

export function QrScanner({ visible, onClose, onScanned }: QrScannerProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const insets = useSafeAreaInsets();
  const [permission, requestPermission] = useCameraPermissions();
  const [invalid, setInvalid] = useState(false);
  const handled = useRef(false);

  const onBarcode = ({ data }: BarcodeScanningResult) => {
    if (handled.current) {
      return;
    }
    if (!isValidDeviceCode(data)) {
      setInvalid(true);
      return;
    }
    handled.current = true;
    void notificationAsync(NotificationFeedbackType.Success).catch(() => undefined);
    onScanned(normalizeDeviceCode(data));
  };

  const close = () => {
    handled.current = false;
    setInvalid(false);
    onClose();
  };

  let body;
  if (!permission) {
    body = null;
  } else if (!permission.granted) {
    body = (
      <View style={styles.permission} testID="qr-permission">
        <Text variant="title" color={colors.white} align="center">
          {t('device.qr.permissionTitle')}
        </Text>
        <Text variant="bodySm" color={colors.white} align="center">
          {permission.canAskAgain ? t('device.qr.permissionAsk') : t('device.qr.permissionDenied')}
        </Text>
        <Button
          title={permission.canAskAgain ? t('device.qr.allow') : t('device.qr.openSettings')}
          onPress={() => (permission.canAskAgain ? void requestPermission() : void Linking.openSettings())}
          testID="qr-permission-button"
        />
      </View>
    );
  } else {
    body = (
      <>
        <CameraView
          style={StyleSheet.absoluteFill}
          facing="back"
          barcodeScannerSettings={{ barcodeTypes: ['qr'] }}
          onBarcodeScanned={visible ? onBarcode : undefined}
          testID="qr-camera"
        />
        <View style={styles.frameWrap} pointerEvents="none">
          <View style={styles.frame} />
          <Text variant="bodySm" color={colors.white} align="center" style={styles.frameHint}>
            {invalid ? t('device.qr.invalid') : t('device.qr.hint')}
          </Text>
        </View>
      </>
    );
  }

  return (
    <Modal visible={visible} animationType="slide" onRequestClose={close} statusBarTranslucent>
      <View style={styles.root} testID="qr-scanner">
        {body}
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={t('common.close')}
          onPress={close}
          style={[styles.close, { top: insets.top + spacing.sm }]}
          testID="qr-close"
        >
          <Icon name="close" color={colors.white} />
        </Pressable>
      </View>
    </Modal>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    root: { flex: 1, backgroundColor: colors.ink },
    permission: { flex: 1, justifyContent: 'center', padding: spacing.xxl, gap: spacing.lg },
    frameWrap: {
      position: 'absolute',
      top: 0,
      right: 0,
      bottom: 0,
      left: 0,
      alignItems: 'center',
      justifyContent: 'center',
      gap: spacing.lg,
    },
    frame: {
      width: FRAME_SIZE,
      height: FRAME_SIZE,
      borderRadius: radius.cardLg,
      borderWidth: sizes.borderDanger,
      borderColor: colors.white,
    },
    frameHint: { paddingHorizontal: spacing.xxl },
    close: {
      position: 'absolute',
      left: spacing.sm,
      width: sizes.touch,
      height: sizes.touch,
      alignItems: 'center',
      justifyContent: 'center',
    },
  });
}
