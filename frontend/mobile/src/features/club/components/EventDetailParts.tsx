import type { ReactNode } from 'react';
import { Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Avatar, Icon, Text, type IconName } from '@/components/ui';
import { fonts, fontSizes, radius, shadows, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { eventLeaderboardMetric, eventLeaderboardRows } from '../logic';
import type { EventLeaderboard } from '../types';

/**
 * Thành phần màn chi tiết sự kiện: nút tròn trên ảnh bìa, dòng thông tin có icon, thanh tab gạch chân,
 * lưới ô số liệu và bảng xếp hạng (render bằng map vì nằm trong ScrollView của màn, không lồng FlatList).
 */

/** Nút tròn nền trắng mờ trên ảnh bìa (quay lại, chia sẻ). */
export function CoverButton({
  icon,
  label,
  onPress,
  testID,
}: {
  icon: IconName;
  label: string;
  onPress: () => void;
  testID: string;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={label}
      onPress={onPress}
      hitSlop={spacing.xs}
      style={({ pressed }) => [styles.coverBtn, pressed && styles.pressed]}
      testID={testID}
    >
      <Icon name={icon} color={colors.ink} />
    </Pressable>
  );
}

export function InfoRow({ icon, children, testID }: { icon: IconName; children: ReactNode; testID?: string }) {
  const styles = useStyles();
  const { colors } = useTheme();
  return (
    <View style={styles.infoRow} testID={testID}>
      <Icon name={icon} size={sizes.icon} color={colors.primary} />
      <Text style={styles.infoText}>{children}</Text>
    </View>
  );
}

export function UnderlineTabs<T extends string>({
  tabs,
  value,
  onChange,
  testIDPrefix = 'event-tab',
}: {
  tabs: { key: T; label: string }[];
  value: T;
  onChange: (key: T) => void;
  testIDPrefix?: string;
}) {
  const styles = useStyles();
  // Từ 4 tab (Leader / người duyệt có thêm tab gắn cờ) thì cuộn ngang, mỗi tab rộng theo chữ
  const scroll = tabs.length > 3;
  const items = tabs.map((tab) => {
    const active = tab.key === value;
    return (
      <Pressable
        key={tab.key}
        accessibilityRole="tab"
        accessibilityState={{ selected: active }}
        onPress={() => onChange(tab.key)}
        style={scroll ? styles.tabScroll : styles.tab}
        testID={`${testIDPrefix}-${tab.key}`}
      >
        <Text style={[styles.tabText, active && styles.tabTextActive]} numberOfLines={1}>
          {tab.label}
        </Text>
        <View style={[styles.tabBar, active && styles.tabBarActive]} />
      </Pressable>
    );
  });
  return scroll ? (
    <ScrollView
      horizontal
      showsHorizontalScrollIndicator={false}
      style={styles.tabs}
      contentContainerStyle={styles.tabsScroll}
      accessibilityRole="tablist"
    >
      {items}
    </ScrollView>
  ) : (
    <View style={styles.tabs} accessibilityRole="tablist">
      {items}
    </View>
  );
}

export type EventStat = { icon: IconName; value: string; label: string; testID: string };

/** Lưới 2 cột ô số liệu: icon lam, số đậm, nhãn xám. */
export function StatGrid({ stats }: { stats: EventStat[] }) {
  const styles = useStyles();
  const { colors } = useTheme();
  return (
    <View style={styles.grid}>
      {stats.map((s) => (
        <View key={s.testID} style={styles.statCard} testID={s.testID}>
          <Icon name={s.icon} size={sizes.icon + spacing.xs} color={colors.primary} />
          <Text style={styles.statValue} numberOfLines={1} adjustsFontSizeToFit>
            {s.value}
          </Text>
          <Text style={styles.statLabel} numberOfLines={1}>
            {s.label}
          </Text>
        </View>
      ))}
    </View>
  );
}

/** Bảng xếp hạng người tham gia: top 3 có huy chương màu, dòng của mình tô lam nhạt. */
export function RankList({ board, myUserId }: { board: EventLeaderboard; myUserId?: string }) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const rows = eventLeaderboardRows(board.entries.items ?? [], board.me, myUserId);
  if (rows.length === 0) {
    return (
      <Text style={styles.empty} testID="event-leaderboard-empty">
        {t('club.event.emptyBoard')}
      </Text>
    );
  }
  const medal = (rank: number | null) =>
    rank === 1 ? colors.gold : rank === 2 ? colors.offline : rank === 3 ? colors.orange : null;
  return (
    <View style={styles.rankList} testID="event-leaderboard">
      {rows.map((item, index) => {
        const mine = item.user.userId === myUserId;
        const color = medal(item.rank);
        return (
          <View
            key={item.user.userId || String(index)}
            style={[styles.rankRow, mine && styles.rankRowMine]}
            testID={`event-rank-${item.user.userId}`}
          >
            <View style={[styles.rankBadge, color ? { backgroundColor: color } : null]}>
              <Text style={[styles.rankText, color ? styles.rankTextMedal : null]}>{item.rank ?? '—'}</Text>
            </View>
            <Avatar uri={item.user.avatarUrl} name={item.user.displayName} />
            <View style={styles.rankMeta}>
              <View style={styles.nameRow}>
                <Text style={styles.rankName} numberOfLines={1}>
                  {mine ? t('club.event.you') : item.user.displayName}
                </Text>
                {item.flagged ? (
                  <Text accessibilityLabel={t('club.event.flagged')} testID={`flag-${item.user.userId}`}>
                    ⚑
                  </Text>
                ) : null}
              </View>
              <Text style={styles.rankSub}>{t('club.event.runCount', { count: item.runCount })}</Text>
            </View>
            <Text style={[styles.rankMetric, mine && { color: colors.primary }]}>
              {eventLeaderboardMetric(board.type, item)}
            </Text>
          </View>
        );
      })}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    pressed: { opacity: 0.8 },
    coverBtn: {
      width: sizes.touch + spacing.xs,
      height: sizes.touch + spacing.xs,
      borderRadius: radius.pill,
      backgroundColor: colors.pillOnLight,
      alignItems: 'center',
      justifyContent: 'center',
      ...shadows.card,
    },
    infoRow: { flexDirection: 'row', alignItems: 'flex-start', gap: spacing.md },
    infoText: {
      flex: 1,
      fontFamily: fonts.regular,
      fontSize: fontSizes.md,
      lineHeight: fontSizes.md * 1.45,
      color: colors.ink,
    },
    tabs: { flexDirection: 'row', borderBottomWidth: sizes.border, borderBottomColor: colors.line },
    tab: { flex: 1, alignItems: 'center', paddingTop: spacing.md },
    tabScroll: { alignItems: 'center', paddingTop: spacing.md, paddingHorizontal: spacing.lg },
    tabsScroll: { flexGrow: 1, flexDirection: 'row' },
    tabText: { fontFamily: fonts.medium, fontSize: fontSizes.lg, color: colors.muted, paddingBottom: spacing.md },
    tabTextActive: { fontFamily: fonts.semibold, color: colors.primary },
    tabBar: { alignSelf: 'stretch', height: sizes.borderDanger + 1, backgroundColor: 'transparent' },
    tabBarActive: { backgroundColor: colors.primary },
    grid: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.md },
    statCard: {
      flexBasis: '47%',
      flexGrow: 1,
      alignItems: 'center',
      gap: spacing.xs,
      paddingVertical: spacing.lg,
      paddingHorizontal: spacing.sm,
      borderRadius: radius.card,
      borderWidth: sizes.border,
      borderColor: colors.primarySoft,
      backgroundColor: colors.surface,
    },
    statValue: { fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink, marginTop: spacing.xs },
    statLabel: { fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.muted },
    empty: {
      fontFamily: fonts.regular,
      fontSize: fontSizes.md,
      color: colors.muted,
      textAlign: 'center',
      paddingVertical: spacing.xl,
    },
    rankList: { gap: spacing.sm },
    rankRow: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      paddingVertical: spacing.md,
      paddingHorizontal: spacing.md,
      borderRadius: radius.card,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    rankRowMine: { backgroundColor: colors.primarySoft, borderColor: colors.primarySoft },
    rankBadge: {
      width: sizes.icon + spacing.sm,
      height: sizes.icon + spacing.sm,
      borderRadius: radius.pill,
      alignItems: 'center',
      justifyContent: 'center',
      backgroundColor: colors.chip,
    },
    rankText: { fontFamily: fonts.bold, fontSize: fontSizes.base, color: colors.ink2 },
    rankTextMedal: { color: colors.white },
    rankMeta: { flex: 1, gap: spacing.xxs },
    nameRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs },
    rankName: { flexShrink: 1, fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.ink },
    rankSub: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    rankMetric: { fontFamily: fonts.number, fontSize: fontSizes.xl + spacing.xxs, color: colors.ink },
  });
}
