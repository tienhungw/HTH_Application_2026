import { StyleSheet, Text as RNText, type TextProps as RNTextProps, type TextStyle } from 'react-native';
import { colors, fonts, fontSizes } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';

/**
 * Chữ thường (Be Vietnam Pro). Trọng lượng chọn bằng family đã nạp (400/500/600/700), không dùng fontWeight để Android
 * hiển thị đúng font.
 */
export type TextVariant = 'h1' | 'h2' | 'title' | 'body' | 'bodySm' | 'label' | 'caption' | 'overline';

const VARIANTS: Record<TextVariant, TextStyle> = {
  h1: { fontFamily: fonts.bold, fontSize: fontSizes.h1, lineHeight: fontSizes.h1 * 1.25, color: colors.ink },
  h2: { fontFamily: fonts.bold, fontSize: fontSizes.h2, lineHeight: fontSizes.h2 * 1.3, color: colors.ink },
  title: { fontFamily: fonts.semibold, fontSize: fontSizes.xl, lineHeight: fontSizes.xl * 1.35, color: colors.ink },
  body: { fontFamily: fonts.regular, fontSize: fontSizes.lg, lineHeight: fontSizes.lg * 1.5, color: colors.ink },
  bodySm: { fontFamily: fonts.regular, fontSize: fontSizes.md, lineHeight: fontSizes.md * 1.45, color: colors.ink },
  label: { fontFamily: fonts.medium, fontSize: fontSizes.base, lineHeight: fontSizes.base * 1.4, color: colors.ink },
  caption: { fontFamily: fonts.regular, fontSize: fontSizes.sm, lineHeight: fontSizes.sm * 1.5, color: colors.muted },
  // Tiêu đề nhóm viết hoa (Guide: 13/600, giãn chữ 1.5)
  overline: {
    fontFamily: fonts.semibold,
    fontSize: fontSizes.sm,
    letterSpacing: 1.5,
    textTransform: 'uppercase',
    color: colors.muted,
  },
};

/** Chiều cao dòng tối thiểu so với cỡ chữ để không cắt dấu tiếng Việt và emoji. */
const MIN_LINE_RATIO = 1.3;

export type TextProps = RNTextProps & {
  variant?: TextVariant;
  color?: string;
  weight?: 'regular' | 'medium' | 'semibold' | 'bold';
  align?: TextStyle['textAlign'];
};

export function Text({ variant = 'body', color, weight, align, style, ...rest }: TextProps) {
  const { colors: activeColors } = useTheme();
  // style chỉ đổi fontSize mà giữ lineHeight của variant thì chữ lớn / emoji / dấu tiếng Việt bị cắt ngọn
  const custom = StyleSheet.flatten(style);
  const variantLineHeight = VARIANTS[variant].lineHeight;
  const lineHeight =
    custom?.fontSize && !custom.lineHeight && variantLineHeight
      ? Math.max(variantLineHeight, Math.ceil(custom.fontSize * MIN_LINE_RATIO))
      : variantLineHeight;
  return (
    <RNText
      {...rest}
      style={[
        VARIANTS[variant],
        lineHeight ? { lineHeight } : null,
        { color: color ?? (variant === 'caption' || variant === 'overline' ? activeColors.muted : activeColors.ink) },
        weight ? { fontFamily: fonts[weight] } : null,
        align ? { textAlign: align } : null,
        style,
      ]}
    />
  );
}

export type NumberTextProps = Omit<RNTextProps, 'children'> & {
  /** Số đã định dạng ("5,24", dùng utils/format). */
  value: string;
  /** Đơn vị nhỏ màu muted ("km"). */
  unit?: string;
  size?: number;
  unitSize?: number;
  weight?: 'semi' | 'bold';
  color?: string;
};

/** Số liệu (km, pace, bpm, kcal, thời gian) bằng Barlow Condensed (Guide: "5,24 km" 56/600, đơn vị 22). */
export function NumberText({
  value,
  unit,
  size = fontSizes.numMd,
  unitSize,
  weight = 'bold',
  color,
  style,
  ...rest
}: NumberTextProps) {
  const { colors: activeColors } = useTheme();
  const family = weight === 'semi' ? fonts.numberSemi : fonts.number;
  return (
    <RNText
      {...rest}
      maxFontSizeMultiplier={rest.maxFontSizeMultiplier ?? 1.3}
      style={[{ fontFamily: family, fontSize: size, lineHeight: size * 1.05, color: color ?? activeColors.ink }, style]}
    >
      {value}
      {unit ? (
        <RNText style={{ fontFamily: family, fontSize: unitSize ?? Math.round(size * 0.4), color: activeColors.muted }}>
          {` ${unit}`}
        </RNText>
      ) : null}
    </RNText>
  );
}
