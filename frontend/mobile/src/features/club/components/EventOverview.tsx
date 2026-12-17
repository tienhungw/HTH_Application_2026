import { useState, type ReactNode } from 'react';
import { Image, Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Avatar, Button, Icon, Tag, Text } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { formatNumber } from '@/utils/format';
import { vnDateTime } from '@/utils/vnTime';
import type { ClubPost, UserSummary } from '../types';

/**
 * Tab Tổng quan và Bài viết CLB của màn chi tiết sự kiện: các thẻ trắng trên nền xám nhạt.
 */

const APP_ICON = require('../../../../assets/images/icon.png');
const POST_LINES = 5;
const AVATAR = 40;
const MAX_AVATARS = 6;

export function OverviewCard({ title, children, testID }: { title?: string; children: ReactNode; testID?: string }) {
  const styles = useStyles();
  return (
    <View style={styles.card} testID={testID}>
      {title ? (
        <>
          <Text style={styles.cardTitle}>{title}</Text>
          <View style={styles.divider} />
        </>
      ) : null}
      {children}
    </View>
  );
}

/** Hàng avatar chồng nhau (người trong bảng xếp hạng) + "+N tham gia". */
export function ParticipantsCard({ users, total }: { users: UserSummary[]; total: number }) {
  const styles = useStyles();
  const { t } = useTranslation();
  const shown = users.slice(0, MAX_AVATARS);
  return (
    <OverviewCard testID="event-participants">
      <View style={styles.participants}>
        {shown.length > 0 ? (
          <View style={[styles.avatarStack, { width: AVATAR + (shown.length - 1) * (AVATAR * 0.62) }]}>
            {shown.map((u, i) => (
              <View key={u.userId} style={[styles.avatarRing, { left: i * AVATAR * 0.62, zIndex: MAX_AVATARS - i }]}>
                <Avatar name={u.displayName} uri={u.avatarUrl} size={AVATAR} />
              </View>
            ))}
          </View>
        ) : null}
        <Text style={styles.participantText}>
          {total > 0 ? (
            <>
              <Text style={styles.participantCount}>{`+ ${formatNumber(total)} `}</Text>
              {t('club.detail.joinedCount')}
            </>
          ) : (
            t('club.detail.noParticipants')
          )}
        </Text>
      </View>
    </OverviewCard>
  );
}

/** Đoạn chữ dài thu gọn sau N dòng, có "Xem thêm / Thu gọn". */
export function ExpandableText({ text, lines, testID }: { text: string; lines: number; testID?: string }) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const [expanded, setExpanded] = useState(false);
  const [overflow, setOverflow] = useState(false);
  return (
    <View style={styles.expandable}>
      <Text
        style={styles.body}
        numberOfLines={expanded ? undefined : lines}
        onTextLayout={(e) => {
          if (!expanded && e.nativeEvent.lines.length >= lines) {
            setOverflow(true);
          }
        }}
        testID={testID}
      >
        {text}
      </Text>
      {overflow ? (
        <Pressable
          accessibilityRole="button"
          onPress={() => setExpanded((v) => !v)}
          hitSlop={spacing.sm}
          style={styles.more}
          testID={testID ? `${testID}-toggle` : undefined}
        >
          <Text style={styles.moreText}>{expanded ? t('club.detail.showLess') : t('club.detail.showMore')}</Text>
          <Icon name="chevronDown" size={sizes.iconSm} color={colors.primary} />
        </Pressable>
      ) : null}
    </View>
  );
}

/** Đơn vị tổ chức: logo + tên dự án, dòng phụ là CLB phối hợp, nút Xem CLB. */
export function OrganizerCard({ clubName, onOpenClub }: { clubName: string; onOpenClub: () => void }) {
  const styles = useStyles();
  const { t } = useTranslation();
  return (
    <OverviewCard title={t('club.detail.organizer')} testID="event-organizer">
      <View style={styles.organizer}>
        <View style={styles.logoRing}>
          <Image source={APP_ICON} style={styles.logo} />
        </View>
        <View style={styles.flex}>
          <Text style={styles.organizerName}>{t('common.appName')}</Text>
          <Text style={styles.muted} numberOfLines={2}>
            {t('club.detail.withClub', { name: clubName })}
          </Text>
        </View>
      </View>
      <Button title={t('club.detail.viewClub')} variant="secondary" onPress={onOpenClub} testID="event-view-club" />
    </OverviewCard>
  );
}

/** Một bài viết của CLB: tác giả, thời gian, tiêu đề, nội dung thu gọn, ảnh, ghim. */
export function PostCard({ post }: { post: ClubPost }) {
  const styles = useStyles();
  const { t } = useTranslation();
  return (
    <View style={styles.card} testID={`event-post-${post.id}`}>
      <View style={styles.author}>
        <Avatar name={post.author?.displayName} uri={post.author?.avatarUrl} size={sizes.avatar - spacing.xs} />
        <View style={styles.flex}>
          <Text style={styles.authorName} numberOfLines={1}>
            {post.author?.displayName ?? ''}
          </Text>
          <Text style={styles.muted}>{vnDateTime(post.createdAt)}</Text>
        </View>
        {post.pinned ? <Tag label={t('club.posts.pinned')} tone="gold" /> : null}
      </View>
      <Text style={styles.postTitle}>{post.title}</Text>
      <ExpandableText text={post.content} lines={POST_LINES} />
      {post.imageUrl ? <Image source={{ uri: post.imageUrl }} style={styles.postImage} resizeMode="cover" /> : null}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    flex: { flex: 1 },
    card: {
      gap: spacing.md,
      padding: spacing.lg + spacing.xxs,
      borderRadius: radius.cardLg,
      backgroundColor: colors.surface,
    },
    cardTitle: { fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink },
    divider: { height: sizes.border, backgroundColor: colors.line },
    participants: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    avatarStack: { height: AVATAR + 4 },
    avatarRing: {
      position: 'absolute',
      top: 0,
      borderRadius: radius.pill,
      borderWidth: 2,
      borderColor: colors.surface,
    },
    participantText: { flex: 1, fontFamily: fonts.regular, fontSize: fontSizes.lg, color: colors.muted },
    participantCount: { fontFamily: fonts.semibold, color: colors.ink },
    expandable: { gap: spacing.sm },
    body: { fontFamily: fonts.regular, fontSize: fontSizes.md, lineHeight: fontSizes.md * 1.55, color: colors.ink2 },
    more: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs, alignSelf: 'flex-start' },
    moreText: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.primary },
    organizer: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    logoRing: {
      width: 56,
      height: 56,
      borderRadius: radius.pill,
      borderWidth: sizes.border,
      borderColor: colors.line,
      overflow: 'hidden',
      alignItems: 'center',
      justifyContent: 'center',
      backgroundColor: colors.surface,
    },
    logo: { width: 56, height: 56 },
    organizerName: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.ink },
    muted: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    author: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    authorName: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.ink },
    postTitle: { fontFamily: fonts.bold, fontSize: fontSizes.lg, color: colors.ink },
    postImage: { width: '100%', height: 180, borderRadius: radius.card },
  });
}
