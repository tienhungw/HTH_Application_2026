import { useState, type ReactNode } from 'react';
import { ActivityIndicator, FlatList, Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { router } from 'expo-router';
import { launchImageLibraryAsync } from 'expo-image-picker';
import { useTranslation } from 'react-i18next';
import { SafeAreaView } from 'react-native-safe-area-context';
import Svg, { Defs, LinearGradient, Rect, Stop, Text as SvgText } from 'react-native-svg';
import { useQueryClient } from '@tanstack/react-query';
import { Avatar, Button, Dialog, ErrorState, Icon, Input, Tag, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import dayjs, { APP_TIMEZONE, dateFormat } from '@/lib/dayjs';
import { useMyProfile } from '@/features/profile';
import { FriendPickerSheet } from '@/features/social';
import { clubApi } from '../api';
import { clubKeys, useClubMutation, useClubRequests, useClubUpload } from '../hooks';
import type { ClubRequest, ClubVisibility, UserSummary } from '../types';

/**
 * Tạo câu lạc bộ, 3 bước (thanh tiến trình trên cùng):
 * 1. Ảnh đại diện, tên (3–100), mô tả (10–1000).
 * 2. Cộng tác viên: bạn bè, tối đa 5. CLB được admin duyệt thì mỗi người nhận lời mời vai trò Cộng tác viên.
 * 3. Quyền riêng tư: Công khai (ai cũng vào được) / Riêng tư (gửi yêu cầu, Trưởng nhóm duyệt).
 * Gửi → POST /clubs/requests; admin nhận thông báo, người tạo nhận thông báo khi được duyệt / từ chối.
 * "Đã gửi" ở góc phải: danh sách yêu cầu của tôi (hủy được khi còn chờ).
 */
type PickedImage = { uri: string };
const MAX_COLLABORATORS = 5;

export function CreateClubScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const client = useQueryClient();
  const me = useMyProfile().data;
  const [mode, setMode] = useState<'form' | 'done' | 'requests'>('form');
  const [step, setStep] = useState(1);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [visibility, setVisibility] = useState<ClubVisibility>('PUBLIC');
  const [avatar, setAvatar] = useState<PickedImage | null>(null);
  const [collaborators, setCollaborators] = useState<UserSummary[]>([]);
  const [pickerOpen, setPickerOpen] = useState(false);
  const [nameError, setNameError] = useState('');
  const upload = useClubUpload('CLUB_REQUEST_AVATAR');
  const create = useClubMutation(
    (body: {
      name: string;
      description: string;
      visibility: string;
      avatarPublicId?: string;
      avatarUrl?: string;
      collaboratorIds?: string[];
    }) => clubApi.createRequest(body),
  );

  const nameOk = name.trim().length >= 3 && name.trim().length <= 100;
  const descOk = description.trim().length >= 10 && description.trim().length <= 1000;

  const chooseAvatar = async () => {
    const result = await launchImageLibraryAsync({
      mediaTypes: ['images'],
      allowsEditing: true,
      aspect: [1, 1],
      quality: 0.82,
    });
    if (!result.canceled && result.assets[0]) setAvatar({ uri: result.assets[0].uri });
  };

  const submit = async () => {
    setNameError('');
    try {
      const media = avatar ? await upload.mutateAsync(avatar.uri) : undefined;
      await create.mutateAsync({
        name: name.trim(),
        description: description.trim(),
        visibility,
        ...(media ? { avatarPublicId: media.publicId, avatarUrl: media.secureUrl } : {}),
        ...(collaborators.length ? { collaboratorIds: collaborators.map((c) => c.userId) } : {}),
      });
      void client.invalidateQueries({ queryKey: clubKeys.requests });
      setMode('done');
    } catch (error) {
      if (isApiError(error) && error.code === 5005) {
        setNameError(t('club.create.nameTaken'));
        setStep(1);
      } else
        toast.error(
          isApiError(error) && error.code === 5008
            ? t('club.create.pendingLimit')
            : isApiError(error) && error.code === 5009
              ? t('club.create.leaderLimit')
              : isApiError(error) && error.code === 5053
                ? t('club.create.invalidCollaborators')
                : getErrorMessage(error),
        );
    }
  };

  const back = () => {
    if (mode === 'requests') setMode('form');
    else if (mode === 'form' && step > 1) setStep(step - 1);
    else router.back();
  };

  const footer =
    mode !== 'form' ? null : step < 3 ? (
      <Button
        title={t('club.create.next')}
        size="lg"
        disabled={step === 1 && !(nameOk && descOk)}
        onPress={() => setStep(step + 1)}
        testID="create-club-next"
      />
    ) : (
      <Button
        title={t('club.create.submit')}
        size="lg"
        loading={upload.isPending || create.isPending}
        onPress={() => void submit()}
        testID="create-club-submit"
      />
    );

  return (
    <SafeAreaView style={styles.safe} edges={['top']} testID="create-club-screen">
      <View style={styles.header}>
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={t('common.back')}
          onPress={back}
          style={styles.headerBtn}
        >
          <Icon name="back" />
        </Pressable>
        <Text style={styles.headerTitle} accessibilityRole="header">
          {mode === 'requests' ? t('club.create.requestsTab') : t('club.create.title')}
        </Text>
        <View style={styles.headerBtn}>
          {mode === 'form' ? (
            <Pressable
              accessibilityRole="button"
              onPress={() => setMode('requests')}
              hitSlop={8}
              testID="my-club-requests-tab"
            >
              <Text style={styles.headerLink}>{t('club.create.sentShort')}</Text>
            </Pressable>
          ) : null}
        </View>
      </View>
      {mode === 'form' ? (
        <View style={styles.progressTrack}>
          <View style={[styles.progressFill, { width: `${(step / 3) * 100}%` }]} />
        </View>
      ) : null}

      {mode === 'requests' ? (
        <RequestsList />
      ) : mode === 'done' ? (
        <View style={styles.done} testID="create-club-done">
          <View style={styles.doneIcon}>
            <Icon name="check" size={40} color={colors.white} />
          </View>
          <Text style={styles.doneTitle}>{t('club.create.doneTitle')}</Text>
          <Text style={styles.doneText}>
            {collaborators.length
              ? t('club.create.doneTextCollaborators', { count: collaborators.length })
              : t('club.create.doneText')}
          </Text>
          <Button
            title={t('club.create.viewRequests')}
            variant="secondary"
            size="lg"
            onPress={() => setMode('requests')}
            style={styles.doneBtn}
          />
          <Button title={t('club.create.backToClubs')} size="lg" onPress={() => router.back()} style={styles.doneBtn} />
        </View>
      ) : (
        <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
          {step === 1 ? (
            <>
              <View style={styles.cover}>
                <Svg width="100%" height="100%" viewBox="0 0 400 170" preserveAspectRatio="xMidYMid slice">
                  <Defs>
                    <LinearGradient id="club-cover" x1="0" y1="0" x2="1" y2="1">
                      <Stop offset="0" stopColor={colors.primarySoft} />
                      <Stop offset="1" stopColor={colors.surface} />
                    </LinearGradient>
                  </Defs>
                  <Rect x={0} y={0} width={400} height={170} fill="url(#club-cover)" />
                  <SvgText
                    x={200}
                    y={120}
                    textAnchor="middle"
                    fontFamily={fonts.number}
                    fontSize={110}
                    fill={colors.primary}
                    opacity={0.08}
                  >
                    VataS
                  </SvgText>
                </Svg>
              </View>
              <View style={styles.form}>
                <Pressable
                  accessibilityRole="button"
                  accessibilityLabel={t('club.create.chooseAvatar')}
                  onPress={() => void chooseAvatar()}
                  style={styles.avatarWrap}
                  testID="club-avatar-pick"
                >
                  <Avatar uri={avatar?.uri} name={name || 'VataS'} size={88} variant="initials" />
                  <View style={styles.avatarBadge}>
                    <Icon name="camera" size={16} color={colors.ink} />
                  </View>
                </Pressable>
                <View>
                  <Input
                    floating
                    required
                    label={t('club.create.name')}
                    value={name}
                    onChangeText={(v) => {
                      setName(v);
                      setNameError('');
                    }}
                    maxLength={100}
                    error={nameError || undefined}
                    testID="create-club-name"
                  />
                  <Text style={styles.counter}>{`${name.length}/100`}</Text>
                </View>
                <View>
                  <Input
                    floating
                    required
                    label={t('club.create.description')}
                    value={description}
                    onChangeText={setDescription}
                    maxLength={1000}
                    multiline
                    testID="create-club-description"
                  />
                  <Text style={styles.counter}>{`${description.length}/1000`}</Text>
                  {description.length > 0 && !descOk ? (
                    <Text style={styles.hint}>{t('club.create.invalidDescription')}</Text>
                  ) : null}
                </View>
              </View>
            </>
          ) : step === 2 ? (
            <Card
              title={t('club.create.collaboratorsTitle')}
              subtitle={t('club.create.collaboratorsHint', { max: MAX_COLLABORATORS })}
            >
              {me ? (
                <PersonRow name={me.displayName ?? ''} avatarUrl={me.avatarUrl} tag={t('club.labels.role.leader')} />
              ) : null}
              {collaborators.map((c) => (
                <PersonRow
                  key={c.userId}
                  name={c.displayName}
                  avatarUrl={c.avatarUrl}
                  tag={t('club.create.collaboratorRole')}
                  onRemove={() => setCollaborators((list) => list.filter((x) => x.userId !== c.userId))}
                />
              ))}
              <Pressable
                accessibilityRole="button"
                disabled={collaborators.length >= MAX_COLLABORATORS}
                onPress={() => setPickerOpen(true)}
                style={[styles.addRow, collaborators.length >= MAX_COLLABORATORS && styles.disabled]}
                testID="create-club-add-collaborator"
              >
                <View style={styles.addIcon}>
                  <Icon name="plus" size={18} color={colors.white} />
                </View>
                <Text style={styles.addText}>{t('club.create.addCollaborator')}</Text>
              </Pressable>
            </Card>
          ) : (
            <Card title={t('club.create.privacyTitle')} subtitle={t('club.create.privacyHint')}>
              {(['PUBLIC', 'PRIVATE'] as const).map((v, i) => (
                <Pressable
                  key={v}
                  accessibilityRole="radio"
                  accessibilityState={{ checked: visibility === v }}
                  onPress={() => setVisibility(v)}
                  style={[styles.radioRow, i > 0 && styles.divider]}
                  testID={`create-club-visibility-${v}`}
                >
                  <View style={[styles.radio, visibility === v && styles.radioOn]}>
                    {visibility === v ? <View style={styles.radioDot} /> : null}
                  </View>
                  <View style={styles.flex}>
                    <Text style={styles.radioTitle}>{v === 'PUBLIC' ? t('club.public') : t('club.private')}</Text>
                    <Text style={styles.radioText}>
                      {v === 'PUBLIC' ? t('club.create.publicHint') : t('club.create.privateHint')}
                    </Text>
                  </View>
                </Pressable>
              ))}
            </Card>
          )}
        </ScrollView>
      )}

      {footer ? <View style={styles.footer}>{footer}</View> : null}
      {pickerOpen ? (
        <FriendPickerSheet
          visible
          multiple
          onClose={() => setPickerOpen(false)}
          onPick={() => undefined}
          onPickMany={(friends) => {
            setCollaborators((list) => {
              const next = [...list];
              for (const f of friends) {
                const u = f.user;
                if (u?.userId && !next.some((x) => x.userId === u.userId) && next.length < MAX_COLLABORATORS) {
                  next.push({ userId: u.userId, displayName: u.displayName ?? '', avatarUrl: u.avatarUrl });
                }
              }
              return next;
            });
            setPickerOpen(false);
          }}
        />
      ) : null}
    </SafeAreaView>
  );
}

function Card({ title, subtitle, children }: { title: string; subtitle: string; children: ReactNode }) {
  const styles = useStyles();
  return (
    <View style={styles.card}>
      <Text style={styles.cardTitle}>{title}</Text>
      <Text style={styles.cardSub}>{subtitle}</Text>
      <View style={styles.cardDivider} />
      {children}
    </View>
  );
}

function PersonRow({
  name,
  avatarUrl,
  tag,
  onRemove,
}: {
  name: string;
  avatarUrl?: string | null;
  tag: string;
  onRemove?: () => void;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  return (
    <View style={styles.person}>
      <Avatar name={name} uri={avatarUrl} size={sizes.avatar} />
      <View style={styles.flex}>
        <Text style={styles.personName} numberOfLines={1}>
          {name}
        </Text>
        <Text style={styles.personTag}>{tag}</Text>
      </View>
      {onRemove ? (
        <Pressable accessibilityRole="button" accessibilityLabel={t('common.delete')} onPress={onRemove} hitSlop={8}>
          <Icon name="close" size={sizes.iconSm} color={colors.muted} />
        </Pressable>
      ) : null}
    </View>
  );
}

function RequestsList() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const requests = useClubRequests(true);
  const cancel = useClubMutation((id: string) => clubApi.cancelRequest(id));
  const [cancelRequest, setCancelRequest] = useState<ClubRequest | null>(null);
  const rows = requests.data?.pages.flatMap((page) => page.items ?? []) ?? [];
  if (requests.isPending) return <ActivityIndicator style={styles.loading} color={colors.primary} />;
  if (requests.isError)
    return (
      <ErrorState
        title={t('club.create.requestsError')}
        message={getErrorMessage(requests.error)}
        actionLabel={t('common.retry')}
        onAction={() => void requests.refetch()}
      />
    );
  return (
    <>
      <FlatList
        data={rows}
        keyExtractor={(item) => item.id}
        contentContainerStyle={styles.content}
        renderItem={({ item }) => (
          <View style={styles.card} testID={`club-request-${item.id}`}>
            <View style={styles.person}>
              <Avatar uri={item.avatarUrl} name={item.name} variant="initials" />
              <View style={styles.flex}>
                <Text style={styles.personName}>{item.name}</Text>
                <Text style={styles.personTag}>
                  {t('club.create.sentAt', { date: dayjs(item.createdAt).tz(APP_TIMEZONE).format(dateFormat()) })}
                </Text>
              </View>
              <Tag
                label={t(`club.create.status.${item.status}`)}
                tone={
                  item.status === 'PENDING'
                    ? 'warn'
                    : item.status === 'APPROVED'
                      ? 'green'
                      : item.status === 'REJECTED'
                        ? 'danger'
                        : 'gray'
                }
              />
            </View>
            {item.rejectReason ? <Text style={styles.reject}>{item.rejectReason}</Text> : null}
            {item.status === 'PENDING' ? (
              <Button
                title={t('club.create.cancelRequest')}
                variant="secondary"
                onPress={() => setCancelRequest(item)}
                testID={`cancel-request-${item.id}`}
              />
            ) : item.status === 'APPROVED' && item.clubId ? (
              <Button
                title={t('club.create.openClub')}
                onPress={() => router.push({ pathname: '/(tabs)/clubs/[clubId]', params: { clubId: item.clubId! } })}
              />
            ) : null}
          </View>
        )}
        onEndReached={() => {
          if (requests.hasNextPage && !requests.isFetchingNextPage) void requests.fetchNextPage();
        }}
        ListEmptyComponent={<Text style={styles.emptyText}>{t('club.create.noRequests')}</Text>}
        testID="my-club-requests"
      />
      <Dialog
        visible={!!cancelRequest}
        title={t('club.create.cancelTitle')}
        message={t('club.create.cancelMessage')}
        confirmLabel={t('club.create.cancelRequest')}
        cancelLabel={t('common.cancel')}
        onCancel={() => setCancelRequest(null)}
        onConfirm={() => {
          if (cancelRequest)
            cancel.mutate(cancelRequest.id, {
              onSuccess: () => toast.show(t('club.create.cancelled')),
              onError: (e) => toast.error(getErrorMessage(e)),
            });
          setCancelRequest(null);
        }}
        testID="cancel-club-request-dialog"
      />
    </>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    safe: { flex: 1, backgroundColor: colors.chip },
    flex: { flex: 1 },
    disabled: { opacity: 0.4 },
    loading: { marginTop: spacing.xxl },
    header: {
      flexDirection: 'row',
      alignItems: 'center',
      height: sizes.header,
      paddingHorizontal: spacing.sm,
      backgroundColor: colors.paper,
    },
    headerBtn: {
      minWidth: sizes.touch + spacing.lg,
      height: sizes.touch,
      alignItems: 'center',
      justifyContent: 'center',
    },
    headerTitle: { flex: 1, textAlign: 'center', fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink },
    headerLink: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.primary },
    progressTrack: { height: 3, backgroundColor: colors.line },
    progressFill: { height: 3, backgroundColor: colors.primary },
    content: { padding: spacing.screen, paddingBottom: spacing.xxxl, gap: spacing.lg },
    cover: { height: 150, marginHorizontal: -spacing.screen, marginTop: -spacing.screen, overflow: 'hidden' },
    form: { gap: spacing.lg, marginTop: -spacing.xxxl - spacing.md },
    avatarWrap: { alignSelf: 'flex-start' },
    avatarBadge: {
      position: 'absolute',
      right: -2,
      bottom: -2,
      width: 32,
      height: 32,
      borderRadius: radius.pill,
      backgroundColor: colors.surface,
      borderWidth: sizes.border,
      borderColor: colors.line,
      alignItems: 'center',
      justifyContent: 'center',
    },
    counter: {
      alignSelf: 'flex-end',
      marginTop: spacing.xs,
      fontFamily: fonts.regular,
      fontSize: fontSizes.sm,
      color: colors.muted,
    },
    hint: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    card: { gap: spacing.md, padding: spacing.lg, borderRadius: radius.cardLg, backgroundColor: colors.surface },
    cardTitle: { fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink },
    cardSub: { fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.muted, marginTop: -spacing.sm },
    cardDivider: { height: sizes.border, backgroundColor: colors.line },
    person: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    personName: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.ink },
    personTag: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    addRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, minHeight: sizes.touch },
    addIcon: {
      width: 28,
      height: 28,
      borderRadius: radius.pill,
      backgroundColor: colors.primary,
      alignItems: 'center',
      justifyContent: 'center',
    },
    addText: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.primary },
    radioRow: { flexDirection: 'row', alignItems: 'flex-start', gap: spacing.md, paddingVertical: spacing.sm },
    divider: { borderTopWidth: sizes.border, borderTopColor: colors.line, paddingTop: spacing.md },
    radio: {
      width: 24,
      height: 24,
      marginTop: 2,
      borderRadius: radius.pill,
      borderWidth: sizes.borderStrong,
      borderColor: colors.inputBorder,
      alignItems: 'center',
      justifyContent: 'center',
    },
    radioOn: { borderColor: colors.primary, borderWidth: 6 },
    radioDot: { width: 8, height: 8, borderRadius: 4, backgroundColor: colors.surface },
    radioTitle: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.ink },
    radioText: { fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.muted, marginTop: spacing.xxs },
    footer: {
      padding: spacing.screen,
      paddingTop: spacing.md,
      backgroundColor: colors.paper,
      borderTopLeftRadius: radius.sheet,
      borderTopRightRadius: radius.sheet,
    },
    done: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: spacing.md, padding: spacing.xxl },
    doneIcon: {
      width: 80,
      height: 80,
      borderRadius: radius.pill,
      backgroundColor: colors.success,
      alignItems: 'center',
      justifyContent: 'center',
    },
    doneTitle: { fontFamily: fonts.bold, fontSize: fontSizes.xxl, color: colors.ink, textAlign: 'center' },
    doneText: {
      fontFamily: fonts.regular,
      fontSize: fontSizes.md,
      lineHeight: fontSizes.md * 1.5,
      color: colors.muted,
      textAlign: 'center',
    },
    doneBtn: { alignSelf: 'stretch' },
    reject: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.dangerText },
    emptyText: { fontFamily: fonts.regular, fontSize: fontSizes.md, color: colors.muted, textAlign: 'center' },
  });
}
