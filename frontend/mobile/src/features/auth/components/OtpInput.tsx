import { useRef, useState, type ComponentRef } from 'react';
import { Pressable, StyleSheet, TextInput, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Text } from '@/components/ui';
import { fonts, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';

/**
 * 6 ô mã OTP (A4): kiểu gạch chân, số Barlow Condensed 32/600; ô đang nhập gạch lam, lỗi gạch đỏ.
 * Một TextInput ẩn nhận cả mã: gõ thì "nhảy" sang ô kế, dán 6 số thì điền đủ 6 ô, bàn phím số, tự điền mã (oneTimeCode).
 */
export const OTP_LENGTH = 6;
const OTP_CELL_HEIGHT = 60; // A4
const OTP_FONT_SIZE = 32; // A4
const OTP_ROW_MAX_WIDTH = 340;

export type OtpInputProps = {
  value: string;
  onChange: (value: string) => void;
  /** Gọi khi đủ 6 số. */
  onComplete?: (value: string) => void;
  error?: string;
  disabled?: boolean;
  autoFocus?: boolean;
};

export function OtpInput({ value, onChange, onComplete, error, disabled = false, autoFocus = true }: OtpInputProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const input = useRef<ComponentRef<typeof TextInput>>(null);
  const [focused, setFocused] = useState(autoFocus);

  const handleChange = (text: string) => {
    const digits = text.replace(/\D/g, '').slice(0, OTP_LENGTH);
    onChange(digits);
    if (digits.length === OTP_LENGTH) {
      onComplete?.(digits);
    }
  };

  return (
    <View style={styles.wrap}>
      <Pressable accessible={false} onPress={() => input.current?.focus()} style={styles.row}>
        {Array.from({ length: OTP_LENGTH }, (_, i) => {
          const active = focused && !disabled && i === Math.min(value.length, OTP_LENGTH - 1);
          return (
            <View
              key={i}
              testID={`otp-cell-${i}`}
              accessibilityLabel={t('auth.otp.digit', { index: i + 1 })}
              style={[
                styles.cell,
                active && styles.cellActive,
                error ? styles.cellError : null,
                disabled && styles.cellDisabled,
              ]}
            >
              <Text style={styles.digit}>{value[i] ?? ''}</Text>
            </View>
          );
        })}
      </Pressable>
      <TextInput
        ref={input}
        testID="otp-input"
        value={value}
        onChangeText={handleChange}
        keyboardType="number-pad"
        textContentType="oneTimeCode"
        autoComplete="one-time-code"
        maxLength={OTP_LENGTH}
        autoFocus={autoFocus}
        editable={!disabled}
        onFocus={() => setFocused(true)}
        onBlur={() => setFocused(false)}
        accessibilityLabel={t('auth.otp.label')}
        style={styles.hidden}
      />
      {error ? (
        <Text variant="caption" color={colors.dangerText} accessibilityLiveRegion="polite" testID="otp-error">
          {error}
        </Text>
      ) : null}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    wrap: { gap: spacing.sm },
    row: { flexDirection: 'row', gap: spacing.md, maxWidth: OTP_ROW_MAX_WIDTH },
    cell: {
      flex: 1,
      height: OTP_CELL_HEIGHT,
      borderBottomWidth: sizes.borderDanger,
      borderBottomColor: colors.inputBorder,
      alignItems: 'center',
      justifyContent: 'center',
    },
    cellActive: { borderBottomColor: colors.primary },
    cellError: { borderBottomColor: colors.danger },
    cellDisabled: { opacity: 0.5 },
    digit: { fontFamily: fonts.numberSemi, fontSize: OTP_FONT_SIZE, color: colors.ink },
    hidden: { position: 'absolute', opacity: 0, width: 1, height: 1 },
  });
}
