import { Linking, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { MapBase, UserPositionLayer } from '@/components/map';
import { Avatar, Button, Sheet, Tag, Text, toast } from '@/components/ui';
import { radius, sizes, spacing } from '@/constants/theme';
import { getErrorMessage } from '@/lib/errors';
import { useSocialSheets } from '@/stores/socialSheets';
import { vnDayMonthYear, vnHourMinute } from '@/utils/vnTime';
import { openConversationWith } from '../hooks';
import { parseSosLocation } from '../logic';
import { useTheme } from '@/hooks/useTheme';

/**
 * SOS của bạn bè (APP_SPEC I1 "Của bạn bè"). Backend không có API xem SOS của người khác: dùng dữ liệu của thông báo
 * FRIEND_SOS (người gửi = actor; nội dung có thời điểm và link https://maps.google.com/?q=lat,lng nếu có vị trí).
 * Bản đồ nhỏ một ghim khi có toạ độ; "Mở bản đồ" (link trong thông báo); "Nhắn tin". Không có số điện thoại trong dữ
 * liệu thông báo → ẩn nút "Gọi điện". FRIEND_SOS_RESOLVED → nhãn lục "Đã an toàn".
 */
const MAP_HEIGHT = 170;

export function FriendSosSheet() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const sos = useSocialSheets((s) => s.friendSos);
  const close = useSocialSheets((s) => s.closeFriendSos);
  const location = parseSosLocation(sos?.body);
  const point = location.lat !== null && location.lng !== null ? { lat: location.lat, lng: location.lng } : null;

  const message = async () => {
    if (!sos?.actorId) {
      return;
    }
    try {
      close();
      await openConversationWith(sos.actorId);
    } catch (e) {
      toast.error(getErrorMessage(e));
    }
  };

  return (
    <Sheet visible={sos !== null} onClose={close} testID="friend-sos-sheet">
      {sos ? (
        <View style={styles.wrap}>
          <View style={styles.row}>
            <Avatar name={sos.actorName} uri={sos.actorAvatar} size={sizes.avatarLg} />
            <View style={styles.flex}>
              <Text variant="title" color={sos.resolved ? colors.ink : colors.dangerText}>
                {sos.resolved
                  ? t('social.sos.resolvedTitle', { name: sos.actorName ?? '' })
                  : t('social.sos.title', { name: sos.actorName ?? '' })}
              </Text>
              {sos.createdAt ? (
                <Text variant="caption">{`${vnHourMinute(sos.createdAt)} · ${vnDayMonthYear(sos.createdAt)}`}</Text>
              ) : null}
            </View>
            {sos.resolved ? <Tag label={t('social.sos.safe')} tone="green" testID="friend-sos-safe" /> : null}
          </View>
          {sos.body ? (
            <Text variant="bodySm" color={colors.ink2}>
              {sos.body}
            </Text>
          ) : null}
          {point ? (
            <View style={styles.map}>
              <MapBase style={styles.flex} initialCenter={point} initialZoom={15} testID="friend-sos-map">
                <UserPositionLayer point={point} />
              </MapBase>
            </View>
          ) : (
            <Text variant="caption" testID="friend-sos-no-location">
              {t('social.sos.noLocation')}
            </Text>
          )}
          <View style={styles.actions}>
            {location.mapUrl ? (
              <Button
                title={t('social.sos.openMap')}
                variant="secondary"
                style={styles.flex}
                onPress={() => void Linking.openURL(location.mapUrl as string)}
                testID="friend-sos-open-map"
              />
            ) : null}
            {sos.actorId ? (
              <Button
                title={t('social.sos.message')}
                style={styles.flex}
                onPress={() => void message()}
                testID="friend-sos-message"
              />
            ) : null}
          </View>
        </View>
      ) : null}
    </Sheet>
  );
}

function useStyles() {
  return StyleSheet.create({
    wrap: { gap: spacing.md },
    row: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    flex: { flex: 1 },
    map: { height: MAP_HEIGHT, borderRadius: radius.card, overflow: 'hidden' },
    actions: { flexDirection: 'row', gap: spacing.sm },
  });
}
