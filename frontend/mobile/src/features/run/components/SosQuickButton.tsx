import { useState } from 'react';
import { StyleSheet } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage } from '@/lib/errors';
import { useSendSos } from '../hooks';
import { HoldButton } from './HoldButton';
import { SosSheet } from './SosSheet';

/**
 * Nút SOS khi chưa chạy (đặt ở header E1): POST /runs/sos chỉ cần đăng nhập, không cần buổi chạy. Giữ 2 giây như nút
 * SOS ở E5 để tránh bấm nhầm. Gửi xong mở SosSheet: kết quả gửi tới từng người và nút "Tôi đã an toàn".
 * Không chạy thì server dùng vị trí điện thoại gửi kèm (không lấy được vị trí vẫn gửi, chỉ không kèm link bản đồ).
 */
export function SosQuickButton() {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const sendSos = useSendSos({ live: false });
  const [sosId, setSosId] = useState<string | null>(null);
  const [open, setOpen] = useState(false);

  const trigger = async () => {
    try {
      const res = await sendSos.mutateAsync(undefined);
      setSosId(res.sosId ?? null);
      toast.show(t('run.sos.banner'));
      setOpen(true);
    } catch (e) {
      toast.error(getErrorMessage(e));
    }
  };

  return (
    <>
      <HoldButton
        holdMs={2000}
        strong
        ringColor={colors.danger}
        disabled={sendSos.isPending}
        onComplete={() => void trigger()}
        accessibilityLabel={t('run.live.sosLabel')}
        style={styles.button}
        testID="sos-quick"
      >
        <Text style={styles.label}>{t('run.live.sos')}</Text>
        <Text style={styles.hint}>{t('run.live.hold2')}</Text>
      </HoldButton>
      <SosSheet visible={open} sosId={sosId} onClose={() => setOpen(false)} />
    </>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    button: {
      height: sizes.touch,
      minWidth: sizes.touch * 2,
      paddingHorizontal: spacing.md,
      borderRadius: radius.pill,
      borderWidth: sizes.borderDanger,
      borderColor: colors.danger,
      backgroundColor: colors.surface,
    },
    label: {
      fontFamily: fonts.bold,
      fontSize: fontSizes.md,
      lineHeight: fontSizes.md + spacing.xxs,
      color: colors.danger,
    },
    hint: { fontSize: fontSizes.xs - 2, lineHeight: fontSizes.xs, color: colors.danger },
  });
