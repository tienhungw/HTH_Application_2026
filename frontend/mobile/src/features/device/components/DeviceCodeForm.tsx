import { useState, type ReactNode } from 'react';
import { Pressable, StyleSheet, TextInput, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Button, Icon, Text } from '@/components/ui';
import { fonts, radius, sizes, spacing } from '@/constants/theme';
import { DEVICE_CODE_MAX, isValidDeviceCode, normalizeDeviceCode, pairErrorMessage } from '../code';
import { usePairDevice } from '../hooks';
import type { MyDevice } from '../types';
import { QrScanner } from './QrScanner';
import { useTheme } from '@/hooks/useTheme';

/**
 * Ghép thiết bị bằng mã (B4-Device.dc.html, D1 phần chưa ghép, D17): icon thiết bị đeo, ô "Mã thiết bị"
 * (Barlow 22, placeholder hth-xxxxxxxxxxxx, tự chuyển chữ thường), nút quét QR 52×52, ghi chú, nút "Kết nối" ghim dưới.
 * POST /devices/pair; lỗi 6001 / 6005 / 6007 / 6008 câu riêng, còn lại message server.
 * children: nút phụ dưới nút Kết nối (B4: "Bỏ qua, kết nối sau").
 */
export type DeviceCodeFormProps = {
  onPaired?: (device: MyDevice) => void;
  children?: ReactNode;
};

const CODE_FONT_SIZE = 22; // B4

export function DeviceCodeForm({ onPaired, children }: DeviceCodeFormProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const pair = usePairDevice();
  const [code, setCode] = useState('');
  const [touched, setTouched] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);
  const [scanning, setScanning] = useState(false);

  const valid = isValidDeviceCode(code);
  const error = serverError ?? (touched && code.trim() !== '' && !valid ? t('device.errors.invalidCode') : null);

  const submit = async (value: string = code) => {
    if (!isValidDeviceCode(value) || pair.isPending) {
      return;
    }
    setServerError(null);
    try {
      const device = await pair.mutateAsync(value);
      onPaired?.(device);
    } catch (e) {
      setServerError(pairErrorMessage(e));
    }
  };

  return (
    <View style={styles.wrap}>
      <View style={styles.iconWrap} accessibilityElementsHidden importantForAccessibility="no-hide-descendants">
        <Icon name="watch" size={sizes.icon + 8} color={colors.primaryDark} />
      </View>
      <View style={styles.field}>
        <Text variant="label" nativeID="device-code-label">
          {t('device.code.label')}
        </Text>
        <View style={styles.row}>
          <TextInput
            value={code}
            onChangeText={(v) => {
              setCode(v.toLowerCase());
              setServerError(null);
            }}
            onBlur={() => {
              setCode((v) => normalizeDeviceCode(v));
              setTouched(true);
            }}
            placeholder={t('device.code.placeholder')}
            placeholderTextColor={colors.offline}
            autoCapitalize="none"
            autoCorrect={false}
            maxLength={DEVICE_CODE_MAX + 4}
            accessibilityLabel={t('device.code.label')}
            accessibilityLabelledBy="device-code-label"
            returnKeyType="done"
            onSubmitEditing={() => void submit(normalizeDeviceCode(code))}
            style={[styles.input, error ? styles.inputError : null]}
            testID="device-code-input"
          />
          <Pressable
            accessibilityRole="button"
            accessibilityLabel={t('device.code.scan')}
            onPress={() => setScanning(true)}
            style={({ pressed }) => [styles.qr, pressed && styles.pressed]}
            testID="device-code-scan"
          >
            <Icon name="qr" />
          </Pressable>
        </View>
        {error ? (
          <Text variant="caption" color={colors.dangerText} accessibilityLiveRegion="polite" testID="device-code-error">
            {error}
          </Text>
        ) : (
          <Text variant="caption">{t('device.code.hint')}</Text>
        )}
      </View>
      <View style={styles.flex} />
      <Button
        title={t('device.code.connect')}
        size="lg"
        disabled={!valid}
        loading={pair.isPending}
        onPress={() => void submit(normalizeDeviceCode(code))}
        testID="device-code-submit"
      />
      {children}
      <QrScanner
        visible={scanning}
        onClose={() => setScanning(false)}
        onScanned={(scanned) => {
          setScanning(false);
          setCode(scanned);
          setTouched(true);
          setServerError(null);
        }}
      />
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    wrap: { flex: 1, gap: spacing.lg + spacing.xxs },
    iconWrap: {
      width: sizes.avatarLg,
      height: sizes.avatarLg,
      borderRadius: radius.pill,
      backgroundColor: colors.primarySoft,
      alignItems: 'center',
      justifyContent: 'center',
    },
    field: { gap: spacing.xs + spacing.xxs },
    row: { flexDirection: 'row', gap: spacing.sm },
    input: {
      flex: 1,
      minWidth: 0,
      height: sizes.input,
      borderWidth: sizes.border,
      borderColor: colors.inputBorder,
      borderRadius: radius.input,
      paddingHorizontal: spacing.md + spacing.xxs,
      backgroundColor: colors.surface,
      color: colors.ink,
      fontFamily: fonts.numberSemi,
      fontSize: CODE_FONT_SIZE,
      letterSpacing: 0.5,
    },
    inputError: { borderColor: colors.danger, borderWidth: sizes.borderStrong },
    qr: {
      width: sizes.input,
      height: sizes.input,
      borderWidth: sizes.border,
      borderColor: colors.inputBorder,
      borderRadius: radius.input,
      backgroundColor: colors.surface,
      alignItems: 'center',
      justifyContent: 'center',
    },
    pressed: { opacity: 0.85 },
    flex: { flex: 1, minHeight: spacing.lg },
  });
}
