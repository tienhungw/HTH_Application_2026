import { useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Button, Chip, DatePickerSheet, Icon, Sheet, Text } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { vnDateString, vnDayMonthYear } from '@/utils/vnTime';
import { EMPTY_EVENT_FILTER, type EventBrowseFilter, type EventPhase } from '../types';

/**
 * "Lọc sự kiện": Tham gia (Tất cả / Đã tham gia / Chưa tham gia), Trạng thái (Tất cả / Sắp diễn ra / Đang diễn ra /
 * Đã kết thúc), Thời gian diễn ra (ngày bắt đầu, ngày kết thúc). Sửa trên bản nháp; "Xác nhận" mới áp dụng.
 */
const JOINED: { value: boolean | null; key: string }[] = [
  { value: null, key: 'joinedAll' },
  { value: true, key: 'joinedYes' },
  { value: false, key: 'joinedNo' },
];
const PHASES: { value: EventPhase | null; key: string }[] = [
  { value: null, key: 'phaseAll' },
  { value: 'UPCOMING', key: 'upcoming' },
  { value: 'ONGOING', key: 'ongoing' },
  { value: 'ENDED', key: 'ended' },
];

export function EventFilterSheet({
  visible,
  value,
  onApply,
  onClose,
}: {
  visible: boolean;
  value: EventBrowseFilter;
  onApply: (filter: EventBrowseFilter) => void;
  onClose: () => void;
}) {
  const styles = useStyles();
  const { t } = useTranslation();
  // Màn cha đổi key mỗi lần mở sheet nên bản nháp luôn bắt đầu từ bộ lọc đang áp dụng
  const [draft, setDraft] = useState(value);
  const [picking, setPicking] = useState<'from' | 'to' | null>(null);
  const [today] = useState(() => vnDateString(Date.now()));

  const isEmpty = draft.joined === null && draft.phase === null && !draft.from && !draft.to;
  const year = Number(today.slice(0, 4));
  return (
    <>
      <Sheet visible={visible} onClose={onClose} title={t('club.browse.filterTitle')} testID="event-filter">
        <View style={styles.section}>
          <Text style={styles.heading}>{t('club.browse.participation')}</Text>
          <View style={styles.chips}>
            {JOINED.map((o) => (
              <Chip
                key={o.key}
                label={t(`club.browse.${o.key}`)}
                selected={draft.joined === o.value}
                onPress={() => setDraft((d) => ({ ...d, joined: o.value }))}
                testID={`filter-joined-${o.key}`}
              />
            ))}
          </View>
        </View>
        <View style={styles.divider} />
        <View style={styles.section}>
          <Text style={styles.heading}>{t('club.browse.phase')}</Text>
          <View style={styles.chips}>
            {PHASES.map((o) => (
              <Chip
                key={o.key}
                label={t(`club.browse.${o.key}`)}
                selected={draft.phase === o.value}
                onPress={() => setDraft((d) => ({ ...d, phase: o.value }))}
                testID={`filter-phase-${o.key}`}
              />
            ))}
          </View>
        </View>
        <View style={styles.divider} />
        <View style={styles.section}>
          <Text style={styles.heading}>{t('club.browse.time')}</Text>
          <View style={styles.dates}>
            <DateBox
              label={t('club.browse.from')}
              value={draft.from}
              onPress={() => setPicking('from')}
              testID="filter-from"
            />
            <DateBox label={t('club.browse.to')} value={draft.to} onPress={() => setPicking('to')} testID="filter-to" />
          </View>
        </View>
        <View style={styles.actions}>
          <Button
            title={t('club.browse.clear')}
            variant="secondary"
            size="lg"
            disabled={isEmpty}
            onPress={() => setDraft(EMPTY_EVENT_FILTER)}
            style={styles.flex}
            testID="filter-clear"
          />
          <Button
            title={t('club.browse.apply')}
            size="lg"
            onPress={() => onApply(draft)}
            style={styles.flex}
            testID="filter-apply"
          />
        </View>
      </Sheet>
      <DatePickerSheet
        visible={picking !== null}
        value={picking === 'from' ? draft.from : picking === 'to' ? draft.to : null}
        initial={today}
        minYear={year - 5}
        maxYear={year + 2}
        title={picking === 'to' ? t('club.browse.to') : t('club.browse.from')}
        onConfirm={(date) => {
          // Ngày kết thúc trước ngày bắt đầu: đẩy đầu kia theo cho khoảng luôn hợp lệ
          setDraft((d) =>
            picking === 'from'
              ? { ...d, from: date, to: d.to && d.to < date ? date : d.to }
              : { ...d, to: date, from: d.from && d.from > date ? date : d.from },
          );
          setPicking(null);
        }}
        onClose={() => setPicking(null)}
        testID="filter-date-picker"
      />
    </>
  );
}

function DateBox({
  label,
  value,
  onPress,
  testID,
}: {
  label: string;
  value: string | null;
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
      style={styles.dateBox}
      testID={testID}
    >
      <Text style={[styles.dateText, !value && styles.placeholder]} numberOfLines={1}>
        {value ? vnDayMonthYear(`${value}T12:00:00+07:00`) : label}
      </Text>
      <Icon name="calendar" size={sizes.iconSm + spacing.xs} color={colors.muted} />
    </Pressable>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    flex: { flex: 1 },
    section: { gap: spacing.md, paddingVertical: spacing.md },
    heading: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.ink },
    chips: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
    divider: { height: sizes.border, backgroundColor: colors.line },
    dates: { flexDirection: 'row', gap: spacing.md },
    dateBox: {
      flex: 1,
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'space-between',
      height: sizes.input,
      paddingHorizontal: spacing.lg,
      borderRadius: radius.input,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    dateText: { fontFamily: fonts.regular, fontSize: fontSizes.md, color: colors.ink },
    placeholder: { color: colors.muted },
    actions: { flexDirection: 'row', gap: spacing.md, marginTop: spacing.lg },
  });
}
