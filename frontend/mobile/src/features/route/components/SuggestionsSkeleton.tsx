import { ActivityIndicator, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Text } from '@/components/ui';
import { radius, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';

/** E3 đang tìm tuyến (~4–5 giây): khung bản đồ xám + 3 thẻ xám + "Đang tìm tuyến phù hợp…". */
export function SuggestionsSkeleton({ mapHeight }: { mapHeight: number }) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  return (
    <View
      style={styles.wrap}
      testID="suggestions-loading"
      accessibilityRole="progressbar"
      accessibilityLabel={t('route.suggestions.loading')}
    >
      <View style={[styles.map, { height: mapHeight }]}>
        <ActivityIndicator color={colors.muted} />
        <Text variant="bodySm" color={colors.muted}>
          {t('route.suggestions.loading')}
        </Text>
      </View>
      {[0, 1, 2].map((i) => (
        <View key={i} style={styles.card} testID="suggestions-skeleton-card">
          <View style={styles.rank} />
          <View style={styles.thumb} />
          <View style={styles.lines}>
            <View style={[styles.line, styles.lineWide]} />
            <View style={styles.line} />
          </View>
        </View>
      ))}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    wrap: { flex: 1 },
    map: { backgroundColor: colors.chip, alignItems: 'center', justifyContent: 'center', gap: spacing.sm },
    card: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      paddingVertical: spacing.md,
      paddingHorizontal: spacing.screen,
      borderBottomWidth: 1,
      borderBottomColor: colors.line,
    },
    rank: { width: 22, height: 26, borderRadius: radius.sm - 4, backgroundColor: colors.disabledBg },
    thumb: { width: 56, height: 56, borderRadius: radius.sm, backgroundColor: colors.disabledBg },
    lines: { flex: 1, gap: spacing.sm },
    line: { height: 12, width: '50%', borderRadius: radius.pill, backgroundColor: colors.disabledBg },
    lineWide: { width: '85%', height: 16 },
  });
}
