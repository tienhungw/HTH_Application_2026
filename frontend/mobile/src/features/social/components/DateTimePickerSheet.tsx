import { useState } from 'react';
import { ScrollView, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Button, Chip, Sheet, Text } from '@/components/ui';
import { spacing } from '@/constants/theme';
import { addDays, vnDateString, vnParts } from '@/utils/vnTime';
import { SOCIAL_LIMITS } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * Chọn ngày giờ hẹn theo giờ Việt Nam (F5), không dùng thư viện date picker: chip ngày (Hôm nay, Ngày mai, … tới 7
 * ngày), chip giờ 00–23, chip phút bước 5. Trả về ngày "yyyy-MM-dd" + "HH:mm"; kiểm tra hợp lệ do màn gọi làm.
 */
export type DateTimePickerSheetProps = {
  visible: boolean;
  date: string;
  time: string;
  now: number;
  onConfirm: (date: string, time: string) => void;
  onClose: () => void;
};

const HOURS = Array.from({ length: 24 }, (_, i) => String(i).padStart(2, '0'));
const MINUTES = Array.from({ length: 12 }, (_, i) => String(i * 5).padStart(2, '0'));

export function DateTimePickerSheet(props: DateTimePickerSheetProps) {
  // Mở lại thì lấy giá trị hiện tại (key theo lần mở)
  return props.visible ? (
    <PickerBody key={`${props.date}${props.time}`} {...props} />
  ) : (
    <Sheet visible={false} onClose={props.onClose} />
  );
}

function PickerBody({ date, time, now, onConfirm, onClose }: DateTimePickerSheetProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const [d, setD] = useState(date);
  const [h, setH] = useState(time.slice(0, 2));
  const [m, setM] = useState(time.slice(3, 5));
  const today = vnDateString(now);
  const days = Array.from({ length: SOCIAL_LIMITS.scheduleMaxAheadDays + 1 }, (_, i) => addDays(today, i));

  const dayLabel = (day: string, i: number) => {
    if (i === 0) {
      return t('social.picker.today');
    }
    if (i === 1) {
      return t('social.picker.tomorrow');
    }
    const p = vnParts(`${day}T00:00:00+07:00`);
    return `${t(`run.weekdayShort.${p.weekday}`)} ${String(p.day).padStart(2, '0')}/${String(p.month).padStart(2, '0')}`;
  };

  return (
    <Sheet visible onClose={onClose} title={t('social.picker.title')} testID="datetime-sheet">
      <Text variant="overline">{t('social.picker.day')}</Text>
      <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.row}>
        {days.map((day, i) => (
          <Chip
            key={day}
            label={dayLabel(day, i)}
            selected={d === day}
            onPress={() => setD(day)}
            testID={`pick-day-${day}`}
          />
        ))}
      </ScrollView>
      <Text variant="overline">{t('social.picker.hour')}</Text>
      <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.row}>
        {HOURS.map((x) => (
          <Chip key={x} label={x} selected={h === x} onPress={() => setH(x)} testID={`pick-hour-${x}`} />
        ))}
      </ScrollView>
      <Text variant="overline">{t('social.picker.minute')}</Text>
      <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.row}>
        {MINUTES.map((x) => (
          <Chip key={x} label={x} selected={m === x} onPress={() => setM(x)} testID={`pick-minute-${x}`} />
        ))}
      </ScrollView>
      <View style={styles.footer}>
        <Text variant="title" color={colors.ink} testID="pick-preview">{`${h}:${m}`}</Text>
        <Button title={t('social.picker.done')} onPress={() => onConfirm(d, `${h}:${m}`)} testID="pick-confirm" />
      </View>
    </Sheet>
  );
}

function useStyles() {
  return StyleSheet.create({
    row: { gap: spacing.sm, paddingVertical: spacing.xs },
    footer: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', marginTop: spacing.sm },
  });
}
