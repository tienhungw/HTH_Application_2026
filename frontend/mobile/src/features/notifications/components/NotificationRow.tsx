import { useState } from 'react';
import { Animated, PanResponder, Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Avatar, Icon, Text, type IconName } from '@/components/ui';
import { radius, shadows, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { relativeTime } from '@/utils/vnTime';
import { groupOf, type NotificationGroup } from '../routing';
import type { AppNotification } from '../types';

/**
 * Một thông báo (C3-Notifications.dc.html): ảnh người gửi (actor) hoặc ô biểu tượng theo nhóm, tiêu đề + nội dung (server
 * đã dịch), thời gian tương đối (quá 7 ngày → dd/MM/yyyy), chấm lam khi chưa đọc. FRIEND_SOS nổi bật nền dangerSoft.
 * Vuốt trái quá ngưỡng → onDelete (màn cho hoàn tác 3 giây); trình đọc màn hình dùng hành động "Xóa".
 */
const SWIPE_DELETE = 96;

export function useRelativeLabel() {
  const { t } = useTranslation();
  return (iso: string | undefined) => {
    if (!iso) {
      return '';
    }
    const r = relativeTime(iso);
    return r.kind === 'date'
      ? r.text
      : r.kind === 'now'
        ? t('notifications.time.now')
        : t(`notifications.time.${r.kind}`, { count: r.count });
  };
}

export type NotificationRowProps = {
  item: AppNotification;
  onPress: (n: AppNotification) => void;
  onDelete: (n: AppNotification) => void;
};

export function NotificationRow({ item, onPress, onDelete }: NotificationRowProps) {
  const { colors } = useTheme();
  const styles = useStyles();
  const { t } = useTranslation();
  const label = useRelativeLabel();
  const [x] = useState(() => new Animated.Value(0));
  const group = groupOf(item.type);
  const sos = item.type === 'FRIEND_SOS';

  const [pan] = useState(() => {
    let deleting = false;
    return PanResponder.create({
      onMoveShouldSetPanResponder: (_e, g) => Math.abs(g.dx) > 12 && Math.abs(g.dx) > Math.abs(g.dy) * 1.5,
      onPanResponderMove: (_e, g) => x.setValue(Math.min(0, g.dx)),
      onPanResponderRelease: (_e, g) => {
        if (g.dx < -SWIPE_DELETE && !deleting) {
          deleting = true;
          Animated.timing(x, { toValue: -600, duration: 180, useNativeDriver: true }).start(() => onDelete(item));
        } else {
          Animated.spring(x, { toValue: 0, useNativeDriver: true }).start();
        }
      },
      onPanResponderTerminate: () => Animated.spring(x, { toValue: 0, useNativeDriver: true }).start(),
    });
  });

  const icon = (
    {
      friends: { icon: 'friends', bg: colors.success },
      clubs: { icon: 'clubs', bg: colors.ink },
      system: { icon: 'run', bg: colors.primary },
    } satisfies Record<NotificationGroup, { icon: IconName; bg: string }>
  )[group];
  return (
    <View style={styles.wrap}>
      <View style={styles.deleteBg}>
        <Icon name="trash" color={colors.white} />
      </View>
      <Animated.View style={{ transform: [{ translateX: x }] }} {...pan.panHandlers}>
        <Pressable
          accessibilityRole="button"
          accessibilityActions={[{ name: 'delete', label: t('notifications.delete') }]}
          onAccessibilityAction={(e) => e.nativeEvent.actionName === 'delete' && onDelete(item)}
          onPress={() => onPress(item)}
          style={({ pressed }) => [styles.row, sos && styles.sos, pressed && styles.pressed]}
          testID={`notification-${item.id}`}
        >
          {item.actor?.displayName ? (
            <Avatar name={item.actor.displayName} uri={item.actor.avatarUrl} size={40} />
          ) : (
            <View style={[styles.icon, { backgroundColor: sos ? colors.danger : icon.bg }]}>
              <Icon name={icon.icon} size={sizes.iconSm} color={colors.white} />
            </View>
          )}
          <View style={styles.body}>
            {item.title ? (
              <Text variant="bodySm" weight="bold" color={sos ? colors.dangerText : colors.ink}>
                {item.title}
              </Text>
            ) : null}
            {item.body ? (
              <Text variant="bodySm" color={sos ? colors.dangerText : colors.ink}>
                {item.body}
              </Text>
            ) : null}
            <Text variant="caption" color={sos ? colors.dangerText : colors.muted}>
              {label(item.createdAt)}
            </Text>
          </View>
          {item.read ? null : (
            <View style={styles.dot} accessibilityLabel={t('notifications.unread')} testID={`unread-${item.id}`} />
          )}
        </Pressable>
      </Animated.View>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    wrap: { marginHorizontal: spacing.lg, marginBottom: spacing.sm, borderRadius: radius.card, overflow: 'hidden' },
    deleteBg: {
      ...StyleSheet.absoluteFill,
      backgroundColor: colors.danger,
      alignItems: 'flex-end',
      justifyContent: 'center',
      paddingRight: spacing.xl,
    },
    row: {
      flexDirection: 'row',
      gap: spacing.md,
      padding: spacing.md,
      paddingHorizontal: spacing.md + spacing.xxs,
      borderRadius: radius.card,
      backgroundColor: colors.surface,
      ...shadows.card,
    },
    sos: { backgroundColor: colors.dangerSoft, borderLeftWidth: 5, borderLeftColor: colors.danger },
    pressed: { opacity: 0.9 },
    icon: { width: 40, height: 40, borderRadius: radius.input, alignItems: 'center', justifyContent: 'center' },
    body: { flex: 1, gap: spacing.xxs },
    dot: { width: 8, height: 8, borderRadius: 4, backgroundColor: colors.primary, marginTop: spacing.sm },
  });
}
