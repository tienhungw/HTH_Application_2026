import { useEffect, useRef, useState, type Dispatch, type SetStateAction } from 'react';
import { Pressable, StyleSheet, TextInput, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Chip, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { GOAL_CONFIG, defaultGoal, formatGoalValue, parseGoalInput, stepGoal } from '../goal';
import type { Goal, GoalType } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * Chọn mục tiêu (E1-Goal.dc.html): 2 nút "Theo quãng đường" / "Theo calo" (D6: không có chạy đường thẳng); số lớn
 * Barlow 80 giữa hai nút −/+ (56×56, giữ để tăng nhanh); chạm vào số để nhập tay (ngoài khoảng → kẹp về biên, báo nhẹ);
 * mức nhanh 3 / 5 / 8 / 10 km hoặc 200 / 300 / 500 kcal.
 */
export type GoalPickerProps = { goal: Goal; onChange: Dispatch<SetStateAction<Goal>> };

const STEP_BUTTON = 56; // E1
const VALUE_SIZE = 80; // E1
const SEGMENT_HEIGHT = 48; // E1
const HOLD_DELAY_MS = 400;
const HOLD_REPEAT_MS = 90;

function StepButton({ label, onStep, testID }: { label: string; onStep: () => void; testID: string }) {
  const styles = useStyles();
  const delay = useRef<ReturnType<typeof setTimeout> | null>(null);
  const repeat = useRef<ReturnType<typeof setInterval> | null>(null);
  const stop = () => {
    if (delay.current) clearTimeout(delay.current);
    if (repeat.current) clearInterval(repeat.current);
    delay.current = null;
    repeat.current = null;
  };
  useEffect(() => stop, []);
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={label}
      onPressIn={() => {
        onStep();
        delay.current = setTimeout(() => {
          repeat.current = setInterval(onStep, HOLD_REPEAT_MS);
        }, HOLD_DELAY_MS);
      }}
      onPressOut={stop}
      style={({ pressed }) => [styles.step, pressed && styles.pressed]}
      testID={testID}
    >
      <Text style={styles.stepText}>{testID.endsWith('minus') ? '−' : '+'}</Text>
    </Pressable>
  );
}

export function GoalPicker({ goal, onChange }: GoalPickerProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const config = GOAL_CONFIG[goal.type];
  const [editing, setEditing] = useState(false);
  const [draft, setDraft] = useState('');
  const unit = t(`route.goal.unit.${goal.type}`);

  const select = (type: GoalType) => {
    if (type !== goal.type) {
      onChange(defaultGoal(type));
      setEditing(false);
    }
  };

  const commit = () => {
    setEditing(false);
    const parsed = parseGoalInput(goal.type, draft);
    if (!parsed) {
      return;
    }
    onChange({ type: goal.type, value: parsed.value });
    if (parsed.clamped) {
      toast.show(
        t('route.goal.clamped', {
          min: formatGoalValue(goal.type, config.min),
          max: formatGoalValue(goal.type, config.max),
          unit,
        }),
      );
    }
  };

  return (
    <View style={styles.wrap}>
      <View style={styles.segment} accessibilityRole="radiogroup">
        {(['DISTANCE', 'CALORIES'] as const).map((type, i) => {
          const active = goal.type === type;
          return (
            <Pressable
              key={type}
              accessibilityRole="radio"
              accessibilityState={{ selected: active }}
              onPress={() => select(type)}
              style={[styles.segmentItem, i > 0 && styles.segmentDivider, active && styles.segmentActive]}
              testID={`goal-type-${type}`}
            >
              <Text style={[styles.segmentText, active && styles.segmentTextActive]}>
                {t(`route.goal.type.${type}`)}
              </Text>
            </Pressable>
          );
        })}
      </View>

      <View style={styles.stepper}>
        <StepButton
          label={t('route.goal.decrease', { step: formatGoalValue(goal.type, config.step), unit })}
          onStep={() => onChange((g) => ({ ...g, value: stepGoal(g.type, g.value, -1) }))}
          testID="goal-minus"
        />
        <View style={styles.center}>
          {editing ? (
            <TextInput
              value={draft}
              onChangeText={setDraft}
              onSubmitEditing={commit}
              onBlur={commit}
              autoFocus
              selectTextOnFocus
              keyboardType="decimal-pad"
              maxLength={6}
              style={styles.valueInput}
              accessibilityLabel={t('route.goal.edit')}
              testID="goal-input"
            />
          ) : (
            <Pressable
              accessibilityRole="button"
              accessibilityLabel={`${formatGoalValue(goal.type, goal.value)} ${unit}. ${t('route.goal.edit')}`}
              onPress={() => {
                setDraft(formatGoalValue(goal.type, goal.value));
                setEditing(true);
              }}
              testID="goal-value"
            >
              <Text style={styles.value}>{formatGoalValue(goal.type, goal.value)}</Text>
            </Pressable>
          )}
          <Text variant="bodySm" color={colors.muted}>
            {t('route.goal.range', {
              unit,
              min: formatGoalValue(goal.type, config.min),
              max: formatGoalValue(goal.type, config.max),
            })}
          </Text>
        </View>
        <StepButton
          label={t('route.goal.increase', { step: formatGoalValue(goal.type, config.step), unit })}
          onStep={() => onChange((g) => ({ ...g, value: stepGoal(g.type, g.value, 1) }))}
          testID="goal-plus"
        />
      </View>

      <View style={styles.presets}>
        {config.presets.map((p) => (
          <Chip
            key={p}
            label={`${formatGoalValue(goal.type, p).replace(/,0$/, '')} ${unit}`}
            tone="dark"
            selected={goal.value === p}
            onPress={() => onChange({ type: goal.type, value: p })}
            testID={`goal-preset-${p}`}
          />
        ))}
      </View>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    wrap: { gap: spacing.lg + spacing.xxs },
    segment: {
      flexDirection: 'row',
      borderWidth: sizes.border,
      borderColor: colors.inputBorder,
      borderRadius: radius.input,
      overflow: 'hidden',
      backgroundColor: colors.surface,
    },
    segmentItem: { flex: 1, height: SEGMENT_HEIGHT, alignItems: 'center', justifyContent: 'center' },
    segmentDivider: { borderLeftWidth: sizes.border, borderLeftColor: colors.inputBorder },
    segmentActive: { backgroundColor: colors.ink },
    segmentText: { fontFamily: fonts.regular, fontSize: fontSizes.md, color: colors.ink },
    segmentTextActive: { fontFamily: fonts.semibold, color: colors.white },
    stepper: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
    step: {
      width: STEP_BUTTON,
      height: STEP_BUTTON,
      borderRadius: radius.card,
      borderWidth: sizes.border,
      borderColor: colors.inputBorder,
      backgroundColor: colors.surface,
      alignItems: 'center',
      justifyContent: 'center',
    },
    stepText: { fontFamily: fonts.regular, fontSize: fontSizes.h1, color: colors.ink },
    pressed: { opacity: 0.8 },
    center: { alignItems: 'center', flex: 1 },
    value: { fontFamily: fonts.numberSemi, fontSize: VALUE_SIZE, lineHeight: VALUE_SIZE * 0.95, color: colors.ink },
    valueInput: {
      fontFamily: fonts.numberSemi,
      fontSize: VALUE_SIZE * 0.7,
      color: colors.ink,
      textAlign: 'center',
      minWidth: STEP_BUTTON * 2,
      borderBottomWidth: sizes.borderDanger,
      borderBottomColor: colors.primary,
      paddingVertical: 0,
    },
    presets: { flexDirection: 'row', justifyContent: 'center', gap: spacing.sm, flexWrap: 'wrap' },
  });
}
