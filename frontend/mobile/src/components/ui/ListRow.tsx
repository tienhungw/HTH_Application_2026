import type { ReactNode } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { sizes, spacing } from '@/constants/theme';
import { Icon } from './Icon';
import { Text } from './Text';
import { useTheme } from '@/hooks/useTheme';

/**
 * Dòng danh sách (H5, F1): cao tối thiểu 50, chữ 16, giá trị phụ 14 muted bên phải, kẻ dưới line, mũi tên tùy chọn.
 */
export type ListRowProps = {
  title: string;
  subtitle?: string;
  value?: string;
  left?: ReactNode;
  right?: ReactNode;
  chevron?: boolean;
  divider?: boolean;
  onPress?: () => void;
  testID?: string;
};

export function ListRow({
  title,
  subtitle,
  value,
  left,
  right,
  chevron = false,
  divider = true,
  onPress,
  testID,
}: ListRowProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const content = (
    <>
      {left}
      <View style={styles.text}>
        <Text variant="body" numberOfLines={1}>
          {title}
        </Text>
        {subtitle ? (
          <Text variant="caption" numberOfLines={2}>
            {subtitle}
          </Text>
        ) : null}
      </View>
      {value ? (
        <Text variant="label" weight="regular" color={colors.muted} numberOfLines={1}>
          {value}
        </Text>
      ) : null}
      {right}
      {chevron ? <Icon name="chevronRight" size={sizes.iconSm} color={colors.muted} /> : null}
    </>
  );
  const style = [styles.row, divider && styles.divider];
  return onPress ? (
    <Pressable
      testID={testID}
      accessibilityRole="button"
      accessibilityLabel={value ? `${title}, ${value}` : title}
      onPress={onPress}
      style={({ pressed }) => [...style, pressed && styles.pressed]}
    >
      {content}
    </Pressable>
  ) : (
    <View testID={testID} style={style}>
      {content}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    row: { minHeight: sizes.button, flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    divider: { borderBottomWidth: sizes.border, borderBottomColor: colors.line },
    text: { flex: 1, paddingVertical: spacing.sm },
    pressed: { backgroundColor: colors.chip },
  });
}
