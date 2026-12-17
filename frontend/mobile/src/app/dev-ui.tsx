import { useState } from 'react';
import { Redirect, router } from 'expo-router';
import { StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import {
  Avatar,
  Button,
  Dialog,
  Input,
  KpiCard,
  ListRow,
  NumberText,
  Screen,
  Sheet,
  StatusPill,
  TabBar,
  Tag,
  Text,
  type TabKey,
  type TagTone,
} from '@/components/ui';
import { fontSizes, radius, sizes, spacing, type ColorName } from '@/constants/theme';
import { api } from '@/lib/api-client';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { formatDistanceValue, formatNumber } from '@/utils/format';
import { useTheme } from '@/hooks/useTheme';

/**
 * Màn so với docs/app/wireframe/Guide.dc.html: mọi thành phần components/ui. Chỉ vào được khi __DEV__.
 * Số liệu ở đây là ví dụ. "Kiểm tra backend" gọi GET /api/v1/auth/me không kèm token, mong đợi 401.
 */
const SWATCHES: ColorName[] = ['primary', 'ink', 'orange', 'purple', 'success', 'gold', 'danger', 'paper'];
const SWATCH_LABEL: Record<string, string> = {
  primary: 'Lam',
  ink: 'Mực',
  orange: 'Cam',
  purple: 'Tím',
  success: 'Lục',
  gold: 'Vàng',
  danger: 'Đỏ',
  paper: 'Giấy',
};
const TAGS: { tone: TagTone; key: string }[] = [
  { tone: 'blue', key: 'tagDistance' },
  { tone: 'orange', key: 'tagFastest' },
  { tone: 'green', key: 'tagOngoing' },
  { tone: 'purple', key: 'tagUpcoming' },
  { tone: 'dark', key: 'tagEnded' },
  { tone: 'warn', key: 'tagReview' },
  { tone: 'gold', key: 'tagLeader' },
  { tone: 'blue', key: 'tagDeputy' },
  { tone: 'gray', key: 'tagMember' },
  { tone: 'danger', key: 'tagError' },
];

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  const styles = useStyles();
  return (
    <View style={styles.section}>
      <Text variant="overline">{title}</Text>
      {children}
    </View>
  );
}

export default function DevUiScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const [password, setPassword] = useState('');
  const [tab, setTab] = useState<string>('index');
  const [sheet, setSheet] = useState(false);
  const [dialog, setDialog] = useState(false);
  const [checking, setChecking] = useState(false);
  const [backend, setBackend] = useState<string | null>(null);

  if (!__DEV__) {
    return <Redirect href="/" />;
  }

  const checkBackend = async () => {
    setChecking(true);
    try {
      await api.get('/api/v1/auth/me', { skipAuth: true });
      setBackend(t('devUi.backendOk'));
    } catch (e) {
      setBackend(isApiError(e) ? `HTTP ${e.httpStatus} · code ${e.code}\n${getErrorMessage(e)}` : getErrorMessage(e));
    } finally {
      setChecking(false);
    }
  };
  const s = (key: string) => t(`devUi.samples.${key}`);

  return (
    <Screen scroll edges={['top', 'bottom']}>
      <View style={styles.hero}>
        <NumberText value={t('common.appName')} size={fontSizes.numLg} color={colors.primary} />
        <Text variant="caption">{t('devUi.subtitle')}</Text>
      </View>

      <Section title={t('devUi.colors')}>
        <View style={styles.swatches}>
          {SWATCHES.map((name) => (
            <View key={name} style={styles.swatchItem}>
              <View
                style={[styles.swatch, { backgroundColor: colors[name] }, name === 'paper' && styles.swatchBorder]}
              />
              <Text variant="caption" weight="semibold" color={colors.ink}>
                {SWATCH_LABEL[name]}
              </Text>
              <Text variant="caption">{colors[name]}</Text>
            </View>
          ))}
        </View>
        <Text variant="caption">{t('devUi.colorsNote')}</Text>
      </Section>

      <Section title={t('devUi.kpi')}>
        <View style={styles.row}>
          <KpiCard kind="km" value={formatDistanceValue(128500, 1)} label={s('kmTotal')} style={styles.flex} />
          <KpiCard kind="week" value={formatDistanceValue(12400, 1)} label={s('kmWeek')} style={styles.flex} />
        </View>
        <View style={styles.row}>
          <KpiCard kind="sessions" value={formatNumber(24)} label={s('sessions')} style={styles.flex} />
          <KpiCard kind="kcal" value={formatNumber(8420)} label={s('kcal')} style={styles.flex} />
        </View>
        <Text variant="caption">{t('devUi.kpiNote')}</Text>
      </Section>

      <Section title={t('devUi.typography')}>
        <NumberText value={formatDistanceValue(5240)} unit="km" size={fontSizes.numLg} weight="semi" />
        <Text variant="caption">{t('devUi.typographyNote')}</Text>
        <Text variant="h1">H1 28/700</Text>
        <Text variant="h2">H2 24/700</Text>
        <Text variant="title">Title 18/600</Text>
        <Text variant="body">Body 16</Text>
        <Text variant="bodySm">Body 15</Text>
        <Text variant="label">Label 14/500</Text>
        <Text variant="caption">Caption 13</Text>
      </Section>

      <Section title={t('devUi.tags')}>
        <View style={styles.wrap}>
          {TAGS.map((tag) => (
            <Tag key={tag.key} tone={tag.tone} label={s(tag.key)} />
          ))}
        </View>
        <View style={styles.wrap}>
          <StatusPill status="running" />
          <StatusPill status="paused" />
          <StatusPill status="finished" />
        </View>
        <View style={styles.row}>
          <StatusPill status="online" />
          <StatusPill status="offline" />
        </View>
      </Section>

      <Section title={t('devUi.buttons')}>
        <Button title={s('primary')} onPress={() => undefined} />
        <Button title={s('secondary')} variant="secondary" onPress={() => undefined} />
        <Button title={s('dangerOutline')} variant="danger-outline" onPress={() => undefined} />
        <Button title={s('disabled')} variant="disabled" />
        <Button title={s('loading')} loading />
      </Section>

      <Section title={t('devUi.inputs')}>
        <Input label={s('email')} autoComplete="username" />
        <Input label={s('password')} password value={password} onChangeText={setPassword} />
        <Input label={s('weight')} keyboardType="decimal-pad" unit="kg" defaultValue="66" />
        <Input label={s('phone')} keyboardType="phone-pad" defaultValue="09123" error={s('phoneError')} />
      </Section>

      <Section title={t('devUi.lists')}>
        <View style={styles.card}>
          <ListRow title={s('rowSettings')} chevron onPress={() => undefined} />
          <ListRow title={s('rowLanguage')} value={s('rowLanguageValue')} onPress={() => undefined} />
          <ListRow
            title={s('personName')}
            subtitle={s('personSub')}
            left={<Avatar name={s('personName')} online />}
            divider={false}
          />
        </View>
        <View style={styles.row}>
          <Avatar name="Nguyễn Minh Anh" size={sizes.avatarLg} />
          <Avatar name="Trần Bình" online={false} />
          <Avatar name="Lê Cường" online />
          <Avatar name={null} />
        </View>
      </Section>

      <Section title={t('devUi.overlays')}>
        <View style={styles.row}>
          <Button title={t('devUi.openSheet')} variant="secondary" onPress={() => setSheet(true)} style={styles.flex} />
          <Button
            title={t('devUi.openDialog')}
            variant="secondary"
            onPress={() => setDialog(true)}
            style={styles.flex}
          />
        </View>
      </Section>

      <Section title={t('devUi.tabBar')}>
        <View style={styles.tabFrame}>
          <TabBar active={tab} onTabPress={(k: TabKey) => setTab(k)} onRunPress={() => setTab('run')} />
        </View>
      </Section>

      <Section title={t('devUi.backend')}>
        <Text variant="caption">{t('devUi.backendHint')}</Text>
        <Button title={t('devUi.checkBackend')} onPress={checkBackend} loading={checking} testID="check-backend" />
        {backend ? (
          <Text variant="bodySm" color={colors.dangerText} testID="backend-result">
            {backend}
          </Text>
        ) : null}
      </Section>

      <Section title={t('devUi.screens')}>
        <Text variant="caption">{t('devUi.screensHint')}</Text>
        <Button
          title={t('devUi.openDevice')}
          variant="secondary"
          onPress={() => router.push('/account/device')}
          testID="dev-open-device"
        />
      </Section>

      <Sheet visible={sheet} onClose={() => setSheet(false)} title={t('devUi.sheetTitle')}>
        <Text variant="bodySm">{t('devUi.sheetBody')}</Text>
        <Button title={t('common.close')} onPress={() => setSheet(false)} />
      </Sheet>
      <Dialog
        visible={dialog}
        title={t('devUi.dialogTitle')}
        message={t('devUi.dialogBody')}
        confirmLabel={t('common.ok')}
        onConfirm={() => setDialog(false)}
        cancelLabel={t('common.cancel')}
        onCancel={() => setDialog(false)}
      />
    </Screen>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    hero: {
      gap: spacing.xs,
      paddingTop: spacing.lg,
      paddingBottom: spacing.lg,
      borderBottomWidth: sizes.borderDanger,
      borderBottomColor: colors.ink,
    },
    section: { gap: spacing.md, paddingTop: spacing.xxl },
    swatches: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
    swatchItem: { width: '23%' },
    swatch: { height: sizes.touch, borderRadius: radius.sm },
    swatchBorder: { borderWidth: sizes.border, borderColor: colors.line },
    row: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm + spacing.xxs },
    wrap: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
    flex: { flex: 1 },
    card: { backgroundColor: colors.surface, borderRadius: radius.card, paddingHorizontal: spacing.lg },
    tabFrame: { borderRadius: radius.input, overflow: 'hidden' },
  });
}
