import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Button, Dialog, Sheet } from '@/components/ui';

/**
 * Sau khi GIỮ nút Kết thúc 1 giây: "Lưu buổi chạy" (FINISH) hoặc "Hủy buổi chạy" (DISCARD, phải xác nhận thêm bằng
 * Dialog). Ghi chú: đủ 100 m và 60 giây mới được tính thành tích.
 */
export type FinishSheetProps = {
  visible: boolean;
  busy: boolean;
  onClose: () => void;
  onSave: () => void;
  onDiscard: () => void;
};

export function FinishSheet({ visible, busy, onClose, onSave, onDiscard }: FinishSheetProps) {
  const { t } = useTranslation();
  const [confirming, setConfirming] = useState(false);
  return (
    <>
      <Sheet visible={visible && !confirming} onClose={onClose} title={t('run.finish.title')} testID="finish-sheet">
        <Button title={t('run.finish.save')} size="lg" loading={busy} onPress={onSave} testID="finish-save" />
        <Button
          title={t('run.finish.discard')}
          variant="danger-outline"
          size="lg"
          disabled={busy}
          onPress={() => setConfirming(true)}
          testID="finish-discard"
        />
      </Sheet>
      <Dialog
        visible={visible && confirming}
        title={t('run.finish.discardTitle')}
        message={t('run.finish.discardMessage')}
        confirmLabel={t('run.finish.discardConfirm')}
        confirmVariant="danger-outline"
        cancelLabel={t('run.finish.discardKeep')}
        onConfirm={() => {
          setConfirming(false);
          onDiscard();
        }}
        onCancel={() => setConfirming(false)}
        testID="finish-discard-dialog"
      />
    </>
  );
}
