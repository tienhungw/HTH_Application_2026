import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { ActivityIndicator, Pressable, StyleSheet, View } from 'react-native';
import { Button, Dialog, ErrorState, Icon, Screen, Sheet, Tag, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useSession } from '@/stores/session';
import { samePhone } from '@/utils/phone';
import {
  EmergencyContactsForm,
  LIMITS,
  newContact,
  useEmergencyContactMutation,
  useEmergencyContacts,
  type ContactDraft,
  type ContactErrors,
  type ContactField,
  type EmergencyContactRequest,
  type EmergencyContactResponse,
  type Relationship,
} from '../index';
import { hasErrors, validateContacts } from '../schemas';

export const contactFailure = (code: unknown, message: string): { field?: ContactField; message: string } | null => {
  if (code === 3008 || code === 3012) return { field: 'phoneNumber', message };
  if (code === 3007 || code === 3010 || code === 3011) return { message };
  return null;
};

const relationshipLabels: Record<Exclude<Relationship, 'other'>, string> = {
  father: 'profile.relationships.father',
  mother: 'profile.relationships.mother',
  spouse: 'profile.relationships.spouse',
  sibling: 'profile.relationships.sibling',
  friend: 'profile.relationships.friend',
};

export function contactDraftFromResponse(
  contact: EmergencyContactResponse | undefined,
  translate: (key: string) => string,
): ContactDraft {
  const relationship = contact?.relationship ?? '';
  const known = (Object.keys(relationshipLabels) as Exclude<Relationship, 'other'>[]).find(
    (key) => relationship === translate(relationshipLabels[key]),
  );
  return {
    ...newContact(contact?.isDefault ?? false),
    contactName: contact?.contactName ?? '',
    phoneNumber: contact?.phoneNumber ?? '',
    relationship: known ?? (relationship ? 'other' : null),
    relationshipOther: known || !relationship ? '' : relationship,
  };
}

export function buildContactRequest(draft: ContactDraft, label: (key: string) => string): EmergencyContactRequest {
  const relationship =
    draft.relationship === 'other'
      ? draft.relationshipOther.trim()
      : draft.relationship
        ? label(relationshipLabels[draft.relationship])
        : '';
  return {
    contactName: draft.contactName.trim(),
    phoneNumber: draft.phoneNumber.trim(),
    ...(relationship ? { relationship } : {}),
    isDefault: draft.isDefault,
  };
}

/** Màn H4 cũ: bọc phần quản lý liên hệ khẩn cấp trong một màn riêng. */
export function ContactsScreen() {
  const { t } = useTranslation();
  return (
    <Screen title={t('profile.contacts.title')} scroll>
      <EmergencyContactsSection />
    </Screen>
  );
}

/**
 * Danh sách liên hệ khẩn cấp (tên, số điện thoại, mối quan hệ) với thêm / sửa / xóa / đặt mặc định; mỗi thao tác lưu
 * ngay qua API (/users/me/emergency-contacts). Dùng ở màn Thông tin tài khoản và màn H4.
 */
export function EmergencyContactsSection() {
  const { t } = useTranslation();
  const styles = useStyles();
  const { colors } = useTheme();
  const ownPhone = useSession((state) => state.account?.phoneNumber);
  const contacts = useEmergencyContacts();
  const mutations = useEmergencyContactMutation();
  const [editing, setEditing] = useState<EmergencyContactResponse | null | undefined>(undefined);
  const [draft, setDraft] = useState<ContactDraft[]>([]);
  const [touched, setTouched] = useState(false);
  const [serverErrors, setServerErrors] = useState<ContactErrors>({});
  const [deleting, setDeleting] = useState<EmergencyContactResponse | null>(null);
  const busy = mutations.create.isPending || mutations.update.isPending;
  const open = (contact?: EmergencyContactResponse) => {
    setDraft([contactDraftFromResponse(contact, t)]);
    setTouched(false);
    setServerErrors({});
    setEditing(contact ?? null);
  };
  const save = async () => {
    const item = draft[0];
    if (!item) return;
    try {
      const body = buildContactRequest(item, t);
      if (editing?.id != null) await mutations.update.mutateAsync({ id: editing.id, body });
      else await mutations.create.mutateAsync(body);
      setEditing(undefined);
    } catch (error) {
      const fieldError = contactFailure(isApiError(error) ? error.code : undefined, getErrorMessage(error));
      if (fieldError?.field) setServerErrors({ 0: { [fieldError.field]: fieldError.message } });
      else if (fieldError) toast.error(fieldError.message);
      else toast.error(getErrorMessage(error));
    }
  };
  const chooseDefault = async (contact: EmergencyContactResponse) => {
    if (contact.id == null) return;
    try {
      await mutations.setDefault.mutateAsync(contact.id);
    } catch (error) {
      const failure = contactFailure(isApiError(error) ? error.code : undefined, getErrorMessage(error));
      toast.error(failure?.message ?? getErrorMessage(error));
    }
  };
  const remove = async () => {
    if (deleting?.id == null) return;
    try {
      await mutations.remove.mutateAsync(deleting.id);
      setDeleting(null);
    } catch (error) {
      const failure = contactFailure(isApiError(error) ? error.code : undefined, getErrorMessage(error));
      toast.error(failure?.message ?? getErrorMessage(error));
    }
  };
  if (contacts.isError)
    return (
      <ErrorState
        title={t('common.loadError')}
        message={getErrorMessage(contacts.error)}
        actionLabel={t('common.retry')}
        onAction={() => void contacts.refetch()}
      />
    );
  const validation = validateContacts(
    draft.map((item) => ({ ...item, isDefault: true })),
    ownPhone,
  );
  const existingDuplicate = draft[0]
    ? (contacts.data ?? []).some(
        (contact) => contact.id !== editing?.id && samePhone(contact.phoneNumber, draft[0].phoneNumber),
      )
    : false;
  const errors: ContactErrors = { ...validation.rows, ...validation.conflicts, ...serverErrors };
  if (existingDuplicate) errors[0] = { ...errors[0], phoneNumber: t('profile.validation.duplicatePhone') };
  const valid =
    draft.length === 1 &&
    !hasErrors(validation.rows) &&
    !hasErrors(validation.conflicts) &&
    !validation.list &&
    !existingDuplicate;
  const updateDraft = (value: ContactDraft[]) => {
    setDraft(value);
    setServerErrors({});
  };
  return (
    <View style={styles.wrap} testID="emergency-contacts">
      {contacts.isPending ? (
        <ActivityIndicator color={colors.primary} />
      ) : (
        (contacts.data ?? []).map((contact, index) => (
          <View key={contact.id} style={[styles.row, index > 0 && styles.rowDivider]} testID={`contact-${contact.id}`}>
            <Pressable accessibilityRole="button" onPress={() => open(contact)} style={styles.main}>
              <View style={styles.iconBox}>
                <Icon name="phone" size={sizes.iconSm} color={colors.primary} />
              </View>
              <View style={styles.flex}>
                <View style={styles.nameRow}>
                  <Text style={styles.name} numberOfLines={1}>
                    {contact.contactName}
                  </Text>
                  {contact.isDefault ? <Tag label={t('profile.contacts.default')} tone="blue" /> : null}
                </View>
                <Text style={styles.sub} numberOfLines={1}>
                  {[contact.phoneNumber, contact.relationship].filter(Boolean).join(' · ')}
                </Text>
              </View>
              <Icon name="edit" size={sizes.iconSm} color={colors.muted} />
            </Pressable>
            <View style={styles.actions}>
              {contact.isDefault ? null : (
                <Pressable
                  accessibilityRole="button"
                  onPress={() => void chooseDefault(contact)}
                  disabled={mutations.setDefault.isPending}
                  hitSlop={spacing.sm}
                >
                  <Text style={styles.link}>{t('profile.contacts.makeDefault')}</Text>
                </Pressable>
              )}
              {contact.isDefault || (contacts.data?.length ?? 0) <= LIMITS.minContacts ? null : (
                <Pressable accessibilityRole="button" onPress={() => setDeleting(contact)} hitSlop={spacing.sm}>
                  <Text style={styles.danger}>{t('common.delete')}</Text>
                </Pressable>
              )}
            </View>
          </View>
        ))
      )}
      {(contacts.data?.length ?? 0) < LIMITS.maxContacts ? (
        <Button title={t('profile.contacts.add')} variant="secondary" onPress={() => open()} testID="contact-add" />
      ) : null}
      <Sheet
        visible={editing !== undefined}
        onClose={() => setEditing(undefined)}
        title={editing?.id ? t('common.edit') : t('profile.contacts.add')}
      >
        <EmergencyContactsForm
          value={draft}
          onChange={updateDraft}
          showAddButton={false}
          errors={errors}
          onBlurField={(_index: number, _field: ContactField) => setTouched(true)}
        />
        {validation.list ? <Text variant="caption">{validation.list}</Text> : null}
        <Button
          title={t('common.save')}
          onPress={() => void save()}
          loading={busy}
          disabled={!valid || (!touched && !draft[0]?.contactName.trim())}
        />
      </Sheet>
      <Dialog
        visible={deleting !== null}
        title={t('common.confirm')}
        message={t('profile.contacts.deleteConfirm')}
        confirmLabel={t('common.delete')}
        confirmVariant="danger-outline"
        cancelLabel={t('common.cancel')}
        onCancel={() => setDeleting(null)}
        onConfirm={() => void remove()}
      />
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    wrap: { gap: spacing.sm },
    flex: { flex: 1 },
    row: { paddingVertical: spacing.sm, gap: spacing.xs },
    rowDivider: { borderTopWidth: sizes.border, borderTopColor: colors.line },
    main: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, minHeight: sizes.touch },
    iconBox: {
      width: sizes.touch - spacing.xs,
      height: sizes.touch - spacing.xs,
      borderRadius: radius.pill,
      backgroundColor: colors.primarySoft,
      alignItems: 'center',
      justifyContent: 'center',
    },
    nameRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    name: { flexShrink: 1, fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.ink },
    sub: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    actions: { flexDirection: 'row', gap: spacing.xl, paddingLeft: sizes.touch - spacing.xs + spacing.md },
    link: { fontFamily: fonts.semibold, fontSize: fontSizes.sm, color: colors.primary },
    danger: { fontFamily: fonts.semibold, fontSize: fontSizes.sm, color: colors.dangerText },
  });
}
