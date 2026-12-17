import { useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Button, Chip, Input, Text, toast } from '@/components/ui';
import { fonts, radius, sizes, spacing } from '@/constants/theme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useRateRun } from '../hooks';
import { NEGATIVE_TAGS, POSITIVE_TAGS, RATING_LIMITS, RunError, type RatingTag, type RunRating } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * E7 Đánh giá tuyến (trong E8, E8-RunDetail.dc.html): 1–5 sao, tối đa 5 nhãn RunRatingTag (tích cực tone lục, tiêu cực
 * tone cam; key lạ bỏ qua), nhận xét ≤ 500 ký tự. PUT /runs/{runId}/rating.
 * Không hiện hạn sửa (editableUntil): hết hạn thì server trả 7012 (hết hạn) → chỉ đọc; 7011 (không đánh giá được) → ẩn mục.
 */
const ALL_TAGS: readonly RatingTag[] = [...POSITIVE_TAGS, ...NEGATIVE_TAGS];
const isKnownTag = (t: string): t is RatingTag => (ALL_TAGS as readonly string[]).includes(t);
const isPositive = (t: RatingTag) => (POSITIVE_TAGS as readonly string[]).includes(t);

export type RatingTagPickerProps = {
  value: readonly RatingTag[];
  onChange: (tags: RatingTag[]) => void;
  readOnly?: boolean;
};

/** Chọn nhãn: đủ 5 thì các nhãn chưa chọn bị khóa. */
export function RatingTagPicker({ value, onChange, readOnly = false }: RatingTagPickerProps) {
  const styles = useStyles();
  const { t } = useTranslation();
  const full = value.length >= RATING_LIMITS.maxTags;
  return (
    <View style={styles.tagsWrap}>
      <View style={styles.tags}>
        {ALL_TAGS.map((tag) => {
          const selected = value.includes(tag);
          return (
            <Chip
              key={tag}
              label={t(`run.rating.tags.${tag}`)}
              selected={selected}
              tone={isPositive(tag) ? 'success' : 'warn'}
              disabled={readOnly || (!selected && full)}
              onPress={() => onChange(selected ? value.filter((x) => x !== tag) : [...value, tag])}
              testID={`rating-tag-${tag}`}
            />
          );
        })}
      </View>
      <Text variant="caption" testID="rating-tag-count">
        {t('run.rating.tagCount', { count: value.length, max: RATING_LIMITS.maxTags })}
      </Text>
    </View>
  );
}

export type RatingSectionProps = { runId: string; rating: RunRating | null | undefined };

export function RatingSection({ runId, rating }: RatingSectionProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const rate = useRateRun(runId);
  const [stars, setStars] = useState(rating?.rating ?? 0);
  const [tags, setTags] = useState<RatingTag[]>((rating?.tags ?? []).filter(isKnownTag));
  const [comment, setComment] = useState(rating?.comment ?? '');
  const [locked, setLocked] = useState(() => !!rating?.editableUntil && Date.parse(rating.editableUntil) < Date.now());
  const [hidden, setHidden] = useState(false);

  if (hidden) {
    return null;
  }

  const save = async () => {
    try {
      await rate.mutateAsync({ rating: stars, tags, comment: comment.trim() || undefined });
      toast.show(t('run.rating.saved'));
    } catch (e) {
      if (isApiError(e) && e.code === RunError.RATING_LOCKED) {
        setLocked(true);
        toast.show(e.message || t('run.rating.locked'));
      } else if (isApiError(e) && e.code === RunError.RUN_NOT_RATEABLE) {
        setHidden(true);
      } else {
        toast.error(getErrorMessage(e));
      }
    }
  };

  return (
    <View style={styles.section} testID="rating-section">
      <View>
        <Text variant="body" weight="semibold" accessibilityRole="header">
          {t('run.rating.title')}
        </Text>
        {locked ? <Text variant="caption">{t('run.rating.locked')}</Text> : null}
      </View>
      <View style={styles.stars} accessibilityRole="radiogroup" accessibilityLabel={t('run.rating.stars')}>
        {[1, 2, 3, 4, 5].map((n) => (
          <Pressable
            key={n}
            accessibilityRole="radio"
            accessibilityState={{ checked: stars === n, disabled: locked }}
            accessibilityLabel={t('run.rating.star', { count: n })}
            disabled={locked}
            onPress={() => setStars(n)}
            style={styles.star}
            testID={`rating-star-${n}`}
          >
            <Text style={[styles.starText, { color: n <= stars ? colors.gold : colors.disabledBg }]}>★</Text>
          </Pressable>
        ))}
      </View>
      <RatingTagPicker value={tags} onChange={setTags} readOnly={locked} />
      <Input
        label={t('run.rating.comment')}
        value={comment}
        onChangeText={setComment}
        multiline
        editable={!locked}
        maxLength={RATING_LIMITS.commentMax}
        testID="rating-comment"
      />
      <Text variant="caption" style={styles.counter}>
        {`${comment.length}/${RATING_LIMITS.commentMax}`}
      </Text>
      {locked ? null : (
        <Button
          title={t('run.rating.save')}
          size="lg"
          disabled={stars < 1}
          loading={rate.isPending}
          onPress={() => void save()}
          testID="rating-save"
        />
      )}
    </View>
  );
}

function useStyles() {
  return StyleSheet.create({
    section: {
      paddingHorizontal: spacing.screen,
      paddingVertical: spacing.lg + spacing.xxs,
      gap: spacing.md + spacing.xxs,
    },
    stars: { flexDirection: 'row', gap: spacing.xs + spacing.xxs },
    star: {
      width: sizes.touch,
      height: sizes.touch,
      alignItems: 'center',
      justifyContent: 'center',
      borderRadius: radius.sm,
    },
    starText: { fontFamily: fonts.regular, fontSize: 30, lineHeight: 34 },
    tagsWrap: { gap: spacing.sm },
    tags: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
    counter: { alignSelf: 'flex-end', marginTop: -spacing.sm },
  });
}
