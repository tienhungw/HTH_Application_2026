import { useMemo, useState } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Avatar, Button, Icon, Input, Sheet, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { clubApi } from '../api';
import { useClubMutation, useMyClubs } from '../hooks';

/**
 * Chia sẻ một buổi chạy đã kết thúc lên CLB: chọn một hoặc nhiều CLB mình đang tham gia, sửa tiêu đề (tùy chọn).
 * Chỉ buổi được chia sẻ mới hiện ở tab "Hoạt động" và được tính vào "Xếp hạng" của CLB.
 */
export function ShareToClubSheet({
  visible,
  runId,
  defaultTitle,
  onClose,
}: {
  visible: boolean;
  runId: string;
  defaultTitle: string;
  onClose: () => void;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const clubs = useMyClubs(visible);
  const [selected, setSelected] = useState<string[]>([]);
  const [title, setTitle] = useState(defaultTitle);
  const [busy, setBusy] = useState(false);
  const share = useClubMutation(({ clubId }: { clubId: string }) =>
    clubApi.shareActivity(clubId, runId, title.trim() || undefined),
  );
  const rows = useMemo(() => clubs.data?.pages.flatMap((p) => p.items ?? []) ?? [], [clubs.data]);

  const submit = async () => {
    setBusy(true);
    let ok = 0;
    let already = 0;
    for (const clubId of selected) {
      try {
        await share.mutateAsync({ clubId });
        ok += 1;
      } catch (e) {
        if (isApiError(e) && e.code === 5051) already += 1;
        else toast.error(getErrorMessage(e));
      }
    }
    setBusy(false);
    if (ok > 0) toast.show(t('club.activity.sharedTo', { count: ok }));
    else if (already > 0) toast.show(t('club.activity.alreadyShared'));
    if (ok > 0 || already > 0) {
      setSelected([]);
      onClose();
    }
  };

  return (
    <Sheet visible={visible} onClose={onClose} title={t('club.activity.shareTitle')} testID="share-to-club">
      <Input
        floating
        label={t('club.activity.titleLabel')}
        value={title}
        onChangeText={setTitle}
        maxLength={100}
        testID="share-to-club-title"
      />
      {clubs.isPending ? (
        <ActivityIndicator color={colors.primary} />
      ) : rows.length === 0 ? (
        <Text style={styles.empty}>{t('club.activity.noClubs')}</Text>
      ) : (
        <View style={styles.list}>
          {rows.map((club) => {
            const on = selected.includes(club.id);
            return (
              <Pressable
                key={club.id}
                accessibilityRole="checkbox"
                accessibilityState={{ checked: on }}
                onPress={() => setSelected((s) => (on ? s.filter((x) => x !== club.id) : [...s, club.id]))}
                style={[styles.row, on && styles.rowOn]}
                testID={`share-club-${club.id}`}
              >
                <Avatar name={club.name} uri={club.avatarUrl} size={sizes.avatar - spacing.xs} variant="initials" />
                <Text style={styles.name} numberOfLines={1}>
                  {club.name}
                </Text>
                <View style={[styles.check, on && styles.checkOn]}>
                  {on ? <Icon name="check" size={14} color={colors.white} /> : null}
                </View>
              </Pressable>
            );
          })}
          {clubs.hasNextPage ? (
            <Button
              title={t('club.activity.moreClubs')}
              variant="secondary"
              loading={clubs.isFetchingNextPage}
              onPress={() => void clubs.fetchNextPage()}
              testID="share-to-club-more"
            />
          ) : null}
        </View>
      )}
      <Button
        title={t('club.activity.shareSubmit')}
        size="lg"
        disabled={selected.length === 0}
        loading={busy}
        onPress={() => void submit()}
        testID="share-to-club-submit"
      />
    </Sheet>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    list: { gap: spacing.sm },
    row: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      padding: spacing.md,
      borderRadius: radius.input,
      borderWidth: sizes.border,
      borderColor: colors.line,
    },
    rowOn: { borderColor: colors.primary, backgroundColor: colors.primarySoft },
    name: { flex: 1, fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.ink },
    check: {
      width: 22,
      height: 22,
      borderRadius: radius.pill,
      borderWidth: sizes.borderStrong,
      borderColor: colors.inputBorder,
      alignItems: 'center',
      justifyContent: 'center',
    },
    checkOn: { backgroundColor: colors.primary, borderColor: colors.primary },
    empty: { fontFamily: fonts.regular, fontSize: fontSizes.md, color: colors.muted, textAlign: 'center' },
  });
}
