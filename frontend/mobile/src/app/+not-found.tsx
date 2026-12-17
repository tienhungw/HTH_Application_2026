import { router } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { Button, Screen, Text } from '@/components/ui';
import { spacing } from '@/constants/theme';

export default function NotFoundScreen() {
  const { t } = useTranslation();
  return (
    <Screen title={t('screens.notFound')}>
      <Text variant="bodySm">{t('screens.notFoundMessage')}</Text>
      <Button title={t('screens.goHome')} onPress={() => router.replace('/')} style={{ marginTop: spacing.xxl }} />
    </Screen>
  );
}
