import type { ReactNode } from 'react';
import { Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { router } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { SafeAreaView } from 'react-native-safe-area-context';
import { Icon, Text, type IconName } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';

/**
 * Khung chung các màn Cài đặt: nền xám nhạt, thanh tiêu đề (quay lại + tên màn ở giữa), nhóm thẻ trắng bo góc, mỗi
 * dòng có icon, nhãn, giá trị phụ và mũi tên.
 */
export function SettingsPage({ title, children, testID }: { title: string; children: ReactNode; testID?: string }) {
  const styles = useStyles();
  const { t } = useTranslation();
  return (
    <SafeAreaView style={styles.safe} edges={['top']} testID={testID}>
      <View style={styles.header}>
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={t('common.back')}
          onPress={() => router.back()}
          style={styles.headerBtn}
          testID="settings-back"
        >
          <Icon name="back" />
        </Pressable>
        <Text style={styles.headerTitle} numberOfLines={1} accessibilityRole="header">
          {title}
        </Text>
        <View style={styles.headerBtn} />
      </View>
      <ScrollView contentContainerStyle={styles.content}>{children}</ScrollView>
    </SafeAreaView>
  );
}

export function SettingsGroup({ title, children }: { title?: string; children: ReactNode }) {
  const styles = useStyles();
  return (
    <View style={styles.group}>
      {title ? <Text style={styles.groupTitle}>{title}</Text> : null}
      <View style={styles.card}>{children}</View>
    </View>
  );
}

export function SettingsRow({
  icon,
  label,
  value,
  onPress,
  danger = false,
  chevron = true,
  testID,
}: {
  icon: IconName;
  label: string;
  value?: string;
  onPress?: () => void;
  danger?: boolean;
  chevron?: boolean;
  testID?: string;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const tint = danger ? colors.dangerText : colors.ink;
  return (
    <Pressable
      accessibilityRole="button"
      onPress={onPress}
      disabled={!onPress}
      style={({ pressed }) => [styles.row, pressed && styles.pressed]}
      testID={testID}
    >
      <Icon name={icon} size={sizes.icon} color={tint} />
      <Text style={[styles.rowLabel, { color: tint }]} numberOfLines={1}>
        {label}
      </Text>
      {value ? (
        <Text style={styles.rowValue} numberOfLines={1}>
          {value}
        </Text>
      ) : null}
      {chevron && onPress ? <Icon name="chevronRight" size={sizes.iconSm} color={colors.muted} /> : null}
    </Pressable>
  );
}

/** Khối chữ (điều khoản, hỏi đáp): tiêu đề đậm + đoạn văn. */
export function TextBlock({ title, body }: { title: string; body: string }) {
  const styles = useStyles();
  return (
    <View style={styles.textBlock}>
      <Text style={styles.textTitle}>{title}</Text>
      <Text style={styles.textBody}>{body}</Text>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    safe: { flex: 1, backgroundColor: colors.chip },
    header: {
      flexDirection: 'row',
      alignItems: 'center',
      height: sizes.header,
      paddingHorizontal: spacing.sm,
      backgroundColor: colors.paper,
      borderBottomWidth: sizes.border,
      borderBottomColor: colors.line,
    },
    headerBtn: { width: sizes.touch + spacing.sm, height: sizes.touch, alignItems: 'center', justifyContent: 'center' },
    headerTitle: { flex: 1, textAlign: 'center', fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink },
    content: { padding: spacing.screen, paddingBottom: spacing.xxxl, gap: spacing.xl },
    group: { gap: spacing.sm },
    groupTitle: { fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink },
    card: {
      borderRadius: radius.cardLg,
      backgroundColor: colors.surface,
      paddingVertical: spacing.xs,
      overflow: 'hidden',
    },
    row: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      minHeight: sizes.buttonLg + spacing.sm,
      paddingHorizontal: spacing.lg,
    },
    pressed: { backgroundColor: colors.chip },
    rowLabel: { flex: 1, fontFamily: fonts.regular, fontSize: fontSizes.lg },
    rowValue: { maxWidth: '45%', fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.muted },
    textBlock: { gap: spacing.xs, padding: spacing.lg },
    textTitle: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.ink },
    textBody: {
      fontFamily: fonts.regular,
      fontSize: fontSizes.md,
      lineHeight: fontSizes.md * 1.55,
      color: colors.ink2,
    },
  });
}
