import { memo } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import type { TFunction } from 'i18next';
import { RouteThumbnail, type Position } from '@/components/map';
import { Button, Tag, Text } from '@/components/ui';
import { fonts, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { formatDistance } from '@/utils/format';
import type { RouteFeature } from '../types';

/**
 * Thẻ tuyến E3 (E3-Suggestions.dc.html): số thứ hạng Barlow 30, RouteThumbnail (SVG, không mở MapView),
 * "5,08 km · 31 phút · 340 kcal" (thiếu thời gian / calo thì bỏ), tối đa 3 highlights server đã dịch, rank 1 → "Đề xuất" ở
 * hàng nhãn, để dòng số liệu đủ chỗ
 * (D11; không tự đặt nhãn "Cảnh đẹp / Ngắn nhất"). Đang chọn: vạch trái 4 màu lam, nền trắng, nút "Xem chi tiết".
 */
export type RouteCardProps = {
  route: RouteFeature;
  selected: boolean;
  onPress: (routeId: string) => void;
  onDetail: (routeId: string) => void;
};

const RANK_SIZE = 30; // E3
const MAX_HIGHLIGHTS = 3;

export function routeSummary(route: RouteFeature, t: TFunction): string {
  const p = route.properties;
  const parts = [formatDistance(p.distanceM)];
  if (typeof p.estimatedDurationSec === 'number') {
    parts.push(t('route.card.minutes', { count: Math.max(1, Math.round(p.estimatedDurationSec / 60)) }));
  }
  if (typeof p.estimatedCalories === 'number') {
    parts.push(t('route.card.kcal', { count: p.estimatedCalories }));
  }
  return parts.join(' · ');
}

export const RouteCard = memo(function RouteCard({ route, selected, onPress, onDetail }: RouteCardProps) {
  const styles = useStyles();
  const { t } = useTranslation();
  const p = route.properties;
  const rank = p.rank ?? 0;
  const highlights = (p.highlights ?? []).slice(0, MAX_HIGHLIGHTS);
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityState={{ selected }}
      accessibilityLabel={t('route.card.label', { rank, summary: routeSummary(route, t) })}
      onPress={() => (selected ? onDetail(p.routeId) : onPress(p.routeId))}
      style={[styles.card, selected && styles.selected]}
      testID={`route-card-${rank}`}
    >
      <Text style={[styles.rank, !selected && styles.rankMuted]}>{rank}</Text>
      <RouteThumbnail coordinates={route.geometry.coordinates as Position[]} testID={`route-thumb-${rank}`} />
      <View style={styles.body}>
        <Text variant="body" weight="semibold" numberOfLines={1} adjustsFontSizeToFit minimumFontScale={0.8}>
          {routeSummary(route, t)}
        </Text>
        {rank === 1 || highlights.length > 0 ? (
          <View style={styles.tags}>
            {rank === 1 ? <Tag label={t('route.card.recommended')} tone="blue" testID="route-recommended" /> : null}
            {highlights.map((h) => (
              <Tag key={h} label={h} tone="gray" />
            ))}
          </View>
        ) : null}
        {selected ? (
          <Button
            title={t('route.card.detail')}
            variant="secondary"
            onPress={() => onDetail(p.routeId)}
            style={styles.detail}
            testID={`route-detail-${rank}`}
          />
        ) : null}
      </View>
    </Pressable>
  );
});

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    card: {
      flexDirection: 'row',
      gap: spacing.md,
      alignItems: 'flex-start',
      paddingVertical: spacing.md,
      paddingLeft: spacing.screen,
      paddingRight: spacing.screen,
      borderBottomWidth: sizes.border,
      borderBottomColor: colors.line,
      borderLeftWidth: 4,
      borderLeftColor: 'transparent',
    },
    selected: { backgroundColor: colors.surface, borderLeftColor: colors.primary, paddingLeft: spacing.lg },
    rank: {
      fontFamily: fonts.numberSemi,
      fontSize: RANK_SIZE,
      lineHeight: RANK_SIZE * 1.1,
      width: 22,
      color: colors.ink,
    },
    rankMuted: { color: colors.muted },
    body: { flex: 1, minWidth: 0, gap: spacing.xs + spacing.xxs },
    tags: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.xs + spacing.xxs },
    detail: { alignSelf: 'flex-start', marginTop: spacing.xs },
  });
}
