import { useTranslation } from 'react-i18next';
import { Screen, Text } from '@/components/ui';

/** Màn tạm giai đoạn 1: chỉ có tiêu đề. */
export function LeaderboardScreen() {
  const { t } = useTranslation();
  return (
    <Screen title={t('screens.leaderboard')}>
      <Text variant="caption">{t('common.comingSoon')}</Text>
    </Screen>
  );
}
