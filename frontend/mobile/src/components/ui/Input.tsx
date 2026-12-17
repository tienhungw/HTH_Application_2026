import { forwardRef, useState, type ComponentRef } from 'react';
import { Pressable, StyleSheet, TextInput, View, type TextInputProps } from 'react-native';
import { useTranslation } from 'react-i18next';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { Icon } from './Icon';
import { Text } from './Text';
import { useTheme } from '@/hooks/useTheme';

/**
 * Ô nhập (A2, B2): nhãn 14/500 ở trên (cách 6), ô cao 52, bo 12, viền inputBorder, nền trắng, chữ 16; lỗi đỏ dưới ô.
 * multiline: ô nhiều dòng (tiểu sử B1), cao tối thiểu gấp đôi.
 * password: nút con mắt (vùng chạm 44) hiện / ẩn mật khẩu. unit: đơn vị bên phải ("kg", "cm", "bpm").
 * floating: nhãn nằm trong ô như placeholder, khi focus / có chữ thì thu nhỏ lên mép trên (A3); required: thêm * đỏ.
 */
export type InputProps = Omit<TextInputProps, 'style'> & {
  label: string;
  error?: string;
  hint?: string;
  password?: boolean;
  unit?: string;
  floating?: boolean;
  required?: boolean;
};

export type InputRef = ComponentRef<typeof TextInput>;

export const Input = forwardRef<InputRef, InputProps>(function Input(
  {
    label,
    error,
    hint,
    password = false,
    unit,
    floating = false,
    required = false,
    editable = true,
    onFocus,
    onBlur,
    onChangeText,
    ...rest
  },
  ref,
) {
  const { t } = useTranslation();
  const { colors: activeColors } = useTheme();
  const styles = useStyles();
  const [hidden, setHidden] = useState(password);
  const [focused, setFocused] = useState(false);
  const [hasText, setHasText] = useState(Boolean(rest.value ?? rest.defaultValue));
  const filled = rest.value !== undefined ? rest.value.length > 0 : hasText;
  const raised = focused || filled;
  const idleBorder = floating ? activeColors.line : activeColors.inputBorder;
  const borderColor = error ? activeColors.danger : focused ? activeColors.primary : idleBorder;
  const labelText = (
    <>
      {label}
      {required ? <Text color={activeColors.danger}>*</Text> : null}
    </>
  );

  return (
    <View style={styles.wrap}>
      {floating ? null : <Text variant="label">{labelText}</Text>}
      <View
        style={[
          styles.box,
          floating && styles.floatingBox,
          { borderColor, borderWidth: error ? sizes.borderStrong : sizes.border },
          { backgroundColor: activeColors.surface },
          !editable && styles.disabled,
          rest.multiline && styles.multilineBox,
        ]}
      >
        {floating ? (
          <Text
            pointerEvents="none"
            numberOfLines={1}
            style={[styles.floatingLabel, raised ? styles.floatingLabelRaised : styles.floatingLabelIdle]}
          >
            {labelText}
          </Text>
        ) : null}
        <TextInput
          ref={ref}
          {...rest}
          onChangeText={(v) => {
            setHasText(v.length > 0);
            onChangeText?.(v);
          }}
          editable={editable}
          secureTextEntry={hidden}
          autoCapitalize={password ? 'none' : rest.autoCapitalize}
          autoCorrect={password ? false : rest.autoCorrect}
          accessibilityLabel={label}
          placeholderTextColor={activeColors.offline}
          onFocus={(e) => {
            setFocused(true);
            onFocus?.(e);
          }}
          onBlur={(e) => {
            setFocused(false);
            onBlur?.(e);
          }}
          style={[styles.input, floating && styles.floatingInput, rest.multiline && styles.multilineInput]}
        />
        {unit ? (
          <Text variant="label" weight="regular" color={activeColors.muted} style={styles.unit}>
            {unit}
          </Text>
        ) : null}
        {password ? (
          <Pressable
            accessibilityRole="button"
            accessibilityLabel={hidden ? t('form.showPassword') : t('form.hidePassword')}
            onPress={() => setHidden((h) => !h)}
            style={styles.eye}
          >
            <Icon name={hidden ? 'eye' : 'eyeOff'} size={sizes.iconSm} color={activeColors.muted} />
          </Pressable>
        ) : null}
      </View>
      {error ? (
        <Text
          variant="caption"
          color={activeColors.dangerText}
          accessibilityLiveRegion="polite"
          testID={rest.testID ? `${rest.testID}-error` : undefined}
        >
          {error}
        </Text>
      ) : hint ? (
        <Text variant="caption">{hint}</Text>
      ) : null}
    </View>
  );
});

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    wrap: { gap: spacing.xs + spacing.xxs },
    box: {
      height: sizes.input,
      borderRadius: radius.input,
      borderWidth: sizes.border,
      backgroundColor: colors.surface,
      flexDirection: 'row',
      alignItems: 'center',
      paddingLeft: spacing.md + spacing.xxs,
    },
    disabled: { backgroundColor: colors.chip },
    floatingBox: { height: sizes.input + spacing.md, paddingLeft: spacing.xl },
    floatingLabel: { position: 'absolute', left: spacing.xl, right: spacing.xxxl + spacing.xl, color: colors.muted },
    floatingLabelIdle: { fontFamily: fonts.regular, fontSize: fontSizes.lg },
    floatingLabelRaised: { top: spacing.sm, fontFamily: fonts.regular, fontSize: fontSizes.sm },
    floatingInput: { paddingTop: spacing.lg + spacing.xs, paddingLeft: 0, paddingBottom: 0 },
    multilineBox: { height: undefined, minHeight: sizes.input * 2, alignItems: 'flex-start' },
    multilineInput: {
      height: undefined,
      minHeight: sizes.input * 2,
      paddingVertical: spacing.md,
      textAlignVertical: 'top',
    },
    input: {
      flex: 1,
      height: '100%',
      fontFamily: fonts.regular,
      fontSize: fontSizes.lg,
      color: colors.ink,
      paddingRight: spacing.md + spacing.xxs,
    },
    unit: { paddingRight: spacing.md + spacing.xxs },
    eye: {
      width: sizes.touch,
      height: sizes.touch,
      alignItems: 'center',
      justifyContent: 'center',
      marginRight: spacing.xs,
    },
  });
}
