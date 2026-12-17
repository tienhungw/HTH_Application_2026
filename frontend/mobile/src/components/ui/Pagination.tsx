import { Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { Icon } from './Icon';
import { Text } from './Text';

/**
 * Dãy nút trang (0-based) cho thanh chuyển trang: luôn có trang đầu, trang cuối và các trang quanh trang hiện tại;
 * khoảng bị bỏ thay bằng '…'. Ví dụ (trang 5 / 10): 0 … 4 5 6 … 9.
 */
export function pageItems(current: number, total: number, around = 1): (number | 'gap')[] {
  if (total <= 0) return [];
  const pages = new Set<number>([0, total - 1]);
  for (let p = current - around; p <= current + around; p++) if (p >= 0 && p < total) pages.add(p);
  const sorted = [...pages].sort((a, b) => a - b);
  const out: (number | 'gap')[] = [];
  sorted.forEach((p, i) => {
    const prev = sorted[i - 1];
    if (prev !== undefined && p - prev === 2) out.push(prev + 1);
    else if (prev !== undefined && p - prev > 2) out.push('gap');
    out.push(p);
  });
  return out;
}

export type PaginationProps = {
  /** Trang hiện tại, tính từ 0 (giống tham số page của API). */
  page: number;
  totalPages: number;
  onChange: (page: number) => void;
  disabled?: boolean;
  testID?: string;
};

/** Thanh chuyển trang: ‹ 1 … 4 5 6 … 10 ›. Ẩn khi không có trang nào; 1 trang thì hai mũi tên mờ. */
export function Pagination({ page, totalPages, onChange, disabled, testID = 'pagination' }: PaginationProps) {
  const { t } = useTranslation();
  const styles = useStyles();
  const { colors } = useTheme();
  if (totalPages < 1) return null;
  const go = (p: number) => {
    if (!disabled && p !== page && p >= 0 && p < totalPages) onChange(p);
  };
  const canPrev = page > 0;
  const canNext = page < totalPages - 1;
  return (
    <View style={styles.row} testID={testID}>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t('common.prevPage')}
        accessibilityState={{ disabled: !canPrev || disabled }}
        onPress={() => go(page - 1)}
        style={[styles.btn, !canPrev && styles.off]}
        testID={`${testID}-prev`}
      >
        <Icon name="back" size={sizes.iconSm} color={colors.ink} />
      </Pressable>
      {pageItems(page, totalPages).map((item, i) =>
        item === 'gap' ? (
          <Text key={`gap-${i}`} style={styles.gap}>
            …
          </Text>
        ) : (
          <Pressable
            key={item}
            accessibilityRole="button"
            accessibilityLabel={t('common.pageN', { page: item + 1 })}
            accessibilityState={{ selected: item === page }}
            onPress={() => go(item)}
            style={[styles.btn, item === page && styles.active]}
            testID={`${testID}-page-${item + 1}`}
          >
            <Text style={[styles.num, item === page && styles.numActive]}>{item + 1}</Text>
          </Pressable>
        ),
      )}
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t('common.nextPage')}
        accessibilityState={{ disabled: !canNext || disabled }}
        onPress={() => go(page + 1)}
        style={[styles.btn, !canNext && styles.off]}
        testID={`${testID}-next`}
      >
        <Icon name="chevronRight" size={sizes.iconSm} color={colors.ink} />
      </Pressable>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    row: {
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'center',
      flexWrap: 'wrap',
      gap: spacing.xs,
      paddingVertical: spacing.md,
    },
    btn: {
      minWidth: 38,
      height: 38,
      paddingHorizontal: spacing.xs,
      borderRadius: radius.input,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
      alignItems: 'center',
      justifyContent: 'center',
    },
    active: { backgroundColor: colors.primary, borderColor: colors.primary },
    off: { opacity: 0.35 },
    num: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.ink },
    numActive: { color: colors.white },
    gap: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.muted, paddingHorizontal: spacing.xs },
  });
}
