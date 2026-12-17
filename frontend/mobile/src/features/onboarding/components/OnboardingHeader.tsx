import { Pressable, StyleSheet, View } from 'react-native';
import { router } from 'expo-router';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useTranslation } from 'react-i18next';
import { Icon, Text } from '@/components/ui';
import { radius, sizes, spacing } from '@/constants/theme';
import { STEP_NUMBER } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * Thanh trên của luồng onboarding (B1–B4.dc.html): "Bước x/4" + 4 vạch tiến độ (vạch đã qua màu mực, còn lại
 * #DCD9D2 = colors.inputBorder gần nhất). B2, B3 có nút quay lại (về bước trước, không mất dữ liệu). B0 (số điện thoại)
 * không tính vào "Bước x/4": chỉ hiện chữ "Hoàn thiện thông tin".
 */
export type OnboardingHeaderProps = { routeName: string };

const TOTAL_STEPS = 4;
const BAR_HEIGHT = 4;

export function OnboardingHeader({ routeName }: OnboardingHeaderProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const insets = useSafeAreaInsets();
  const step = STEP_NUMBER[routeName as keyof typeof STEP_NUMBER] as number | undefined;
  const canGoBack = routeName === 'health' || routeName === 'contacts';

  let label = t('onboarding.header.title');
  if (step === TOTAL_STEPS) {
    label = t('onboarding.header.stepSaved', { step, total: TOTAL_STEPS });
  } else if (step) {
    label = t('onboarding.header.step', { step, total: TOTAL_STEPS });
  }

  return (
    <View style={[styles.wrap, { paddingTop: insets.top + spacing.sm }]} testID="onboarding-header">
      {canGoBack ? (
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={t('common.back')}
          onPress={() => router.back()}
          style={styles.back}
          testID="onboarding-back"
        >
          <Icon name="back" />
        </Pressable>
      ) : null}
      <View style={[styles.body, !canGoBack && styles.bodyNoBack]}>
        <View style={styles.labels}>
          <Text variant="label" weight="regular" color={colors.muted} testID="onboarding-step">
            {label}
          </Text>
          {step === 1 ? (
            <Text variant="label" weight="regular" color={colors.muted}>
              {t('onboarding.header.title')}
            </Text>
          ) : null}
        </View>
        {step ? (
          <View
            style={styles.bars}
            accessibilityRole="progressbar"
            accessibilityValue={{ min: 0, max: TOTAL_STEPS, now: step }}
          >
            {Array.from({ length: TOTAL_STEPS }, (_, i) => (
              <View key={i} style={[styles.bar, { backgroundColor: i < step ? colors.ink : colors.inputBorder }]} />
            ))}
          </View>
        ) : null}
      </View>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    wrap: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.xs,
      paddingLeft: spacing.sm,
      paddingRight: spacing.screen,
      backgroundColor: colors.paper,
    },
    back: { width: sizes.touch, height: sizes.touch, alignItems: 'center', justifyContent: 'center' },
    body: { flex: 1, gap: spacing.sm, minHeight: sizes.touch, justifyContent: 'center' },
    bodyNoBack: { paddingLeft: spacing.md },
    labels: { flexDirection: 'row', justifyContent: 'space-between' },
    bars: { flexDirection: 'row', gap: spacing.xs + spacing.xxs },
    bar: { flex: 1, height: BAR_HEIGHT, borderRadius: radius.pill },
  });
}
