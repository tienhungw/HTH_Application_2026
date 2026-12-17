import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Button } from '@/components/ui';
import { ShareToClubSheet } from '@/features/club';
import { greetingPeriod } from '@/utils/vnTime';

/**
 * "Chia sẻ lên CLB": buổi chạy chỉ xuất hiện ở tab Hoạt động / Xếp hạng của CLB khi người chạy chủ động chia sẻ.
 * Tiêu đề mặc định theo buổi (sáng / trưa / chiều / tối, giờ Việt Nam).
 */
export function ShareToClubButton({ runId, startedAt }: { runId: string; startedAt?: string | null }) {
  const { t } = useTranslation();
  const [open, setOpen] = useState(false);
  const defaultTitle = t(`club.activity.defaultTitle.${greetingPeriod(startedAt ? new Date(startedAt) : new Date())}`);
  return (
    <>
      <Button
        title={t('club.activity.shareToClub')}
        variant="secondary"
        size="lg"
        onPress={() => setOpen(true)}
        testID="run-share-club"
      />
      {open ? (
        <ShareToClubSheet visible runId={runId} defaultTitle={defaultTitle} onClose={() => setOpen(false)} />
      ) : null}
    </>
  );
}
