import { StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Text } from '@/components/ui';
import { radius, spacing } from '@/constants/theme';
import { translateScoreBreakdown } from '../scores';
import type { ComponentScore } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * "Vì sao tuyến này hợp với bạn" (E4-RouteDetail.dc.html, D12): mỗi thành phần scoreBreakdown một thanh ngang, độ dài =
 * score (0–1), sắp theo weight giảm dần. Rỗng → không hiện mục.
 */
const LABEL_WIDTH = 150; // E4
const BAR_HEIGHT = 8; // E4

export function ScoreBars({ breakdown }: { breakdown: Record<string, ComponentScore> | null | undefined }) {
  const styles = useStyles();
  const { t } = useTranslation();
  const bars = translateScoreBreakdown(breakdown, (key) => t(`route.scores.${key}`));
  if (bars.length === 0) {
    return null;
  }
  return (
    <View style={styles.section} testID="score-bars">
      <Text variant="body" weight="semibold" accessibilityRole="header">
        {t('route.detail.why')}
      </Text>
      {bars.map((bar) => (
        <View
          key={bar.key}
          style={styles.row}
          accessible
          accessibilityLabel={`${bar.label} ${Math.round(bar.score * 100)}%`}
          testID={`score-${bar.key}`}
        >
          <Text variant="label" weight="regular" style={styles.label} numberOfLines={1}>
            {bar.label}
          </Text>
          <View style={styles.track}>
            <View style={[styles.fill, { width: `${Math.round(bar.score * 100)}%` }]} />
          </View>
        </View>
      ))}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    section: { gap: spacing.sm + spacing.xxs, borderTopWidth: 1, borderTopColor: colors.line, paddingTop: spacing.lg },
    row: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    label: { width: LABEL_WIDTH },
    track: { flex: 1, height: BAR_HEIGHT, borderRadius: radius.pill, backgroundColor: colors.disabledBg },
    fill: { height: '100%', borderRadius: radius.pill, backgroundColor: colors.ink }, // E4: thanh màu mực
  });
}
