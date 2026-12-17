import { Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Button, Chip, Icon, Input, Tag, Text } from '@/components/ui';
import { radius, sizes, spacing } from '@/constants/theme';
import {
  LIMITS,
  RELATIONSHIPS,
  type ContactDraft,
  type ContactErrors,
  type ContactField,
  type Relationship,
} from '../types';
import { useTheme } from '@/hooks/useTheme';
import { digitsOnly, PHONE_INPUT_MAX_LENGTH } from '@/utils/phone';

/**
 * Người liên hệ khẩn cấp dùng chung B3 (onboarding) và H4 (giai đoạn 9), theo B3-Contacts.dc.html và D7:
 * mỗi dòng Họ tên, SĐT, Mối quan hệ (Bố, Mẹ, Vợ/Chồng, Anh/Chị/Em, Bạn bè, Khác → nhập tay ≤ 30).
 * 1–5 người; nút "Thêm người liên hệ" ẩn khi đủ 5; luôn đúng một người mặc định (người đầu tiên lúc đầu).
 */
let nextKey = 0;
export const newContact = (isDefault = false): ContactDraft => ({
  key: `contact-${Date.now()}-${nextKey++}`,
  contactName: '',
  phoneNumber: '',
  relationship: null,
  relationshipOther: '',
  isDefault,
});

/** Đảm bảo đúng một người mặc định: không có ai thì người đầu tiên; nhiều người thì giữ người đầu tiên đang mặc định. */
export function ensureOneDefault(list: ContactDraft[]): ContactDraft[] {
  if (list.length === 0) {
    return list;
  }
  const first = Math.max(
    0,
    list.findIndex((c) => c.isDefault),
  );
  return list.map((c, i) => (c.isDefault === (i === first) ? c : { ...c, isDefault: i === first }));
}

export const addContact = (list: ContactDraft[]): ContactDraft[] =>
  list.length >= LIMITS.maxContacts ? list : ensureOneDefault([...list, newContact(list.length === 0)]);

export const removeContact = (list: ContactDraft[], index: number): ContactDraft[] =>
  list.length <= LIMITS.minContacts ? list : ensureOneDefault(list.filter((_, i) => i !== index));

export const setDefaultContact = (list: ContactDraft[], index: number): ContactDraft[] =>
  list.map((c, i) => ({ ...c, isDefault: i === index }));

export type EmergencyContactsFormProps = {
  value: ContactDraft[];
  onChange: (value: ContactDraft[]) => void;
  showAddButton?: boolean;
  errors?: ContactErrors;
  listError?: string | null;
  onBlurField?: (index: number, field: ContactField) => void;
};

export function EmergencyContactsForm({
  value,
  onChange,
  showAddButton = true,
  errors = {},
  listError,
  onBlurField,
}: EmergencyContactsFormProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const update = (index: number, patch: Partial<ContactDraft>) =>
    onChange(value.map((c, i) => (i === index ? { ...c, ...patch } : c)));

  return (
    <View style={styles.list}>
      {value.map((contact, index) => {
        const rowErrors = errors[index] ?? {};
        const hasRowError = Object.keys(rowErrors).length > 0;
        return (
          <View
            key={contact.key}
            style={[styles.card, hasRowError && styles.cardError]}
            testID={`contact-${index}`}
            accessibilityLabel={t('profile.contacts.rowTitle', { index: index + 1 })}
          >
            <View style={styles.cardHeader}>
              <Text variant="label" weight="semibold" style={styles.flex}>
                {t('profile.contacts.rowTitle', { index: index + 1 })}
              </Text>
              {contact.isDefault ? (
                <Tag label={t('profile.contacts.default')} tone="blue" testID={`contact-${index}-default`} />
              ) : (
                <Pressable
                  accessibilityRole="button"
                  accessibilityLabel={t('profile.contacts.makeDefault')}
                  onPress={() => onChange(setDefaultContact(value, index))}
                  style={styles.iconButton}
                  testID={`contact-${index}-make-default`}
                >
                  <Icon name="star" size={sizes.iconSm} color={colors.muted} />
                </Pressable>
              )}
              {value.length > LIMITS.minContacts ? (
                <Pressable
                  accessibilityRole="button"
                  accessibilityLabel={t('profile.contacts.remove')}
                  onPress={() => onChange(removeContact(value, index))}
                  style={styles.iconButton}
                  testID={`contact-${index}-remove`}
                >
                  <Icon name="trash" size={sizes.iconSm} color={colors.muted} />
                </Pressable>
              ) : null}
            </View>
            <Input
              label={t('profile.contacts.name')}
              value={contact.contactName}
              onChangeText={(v) => update(index, { contactName: v })}
              onBlur={() => onBlurField?.(index, 'contactName')}
              maxLength={LIMITS.contactNameMax}
              autoCapitalize="words"
              error={rowErrors.contactName}
              testID={`contact-${index}-name`}
            />
            <Input
              label={t('profile.contacts.phone')}
              value={contact.phoneNumber}
              onChangeText={(v) => update(index, { phoneNumber: digitsOnly(v) })}
              onBlur={() => onBlurField?.(index, 'phoneNumber')}
              keyboardType="number-pad"
              maxLength={PHONE_INPUT_MAX_LENGTH}
              placeholder={t('profile.contacts.phonePlaceholder')}
              error={rowErrors.phoneNumber}
              testID={`contact-${index}-phone`}
            />
            <View style={styles.relationship}>
              <Text variant="label">{t('profile.contacts.relationship')}</Text>
              <View style={styles.chips}>
                {RELATIONSHIPS.map((r: Relationship) => (
                  <Chip
                    key={r}
                    label={t(`profile.relationships.${r}`)}
                    tone="dark"
                    size="md"
                    selected={contact.relationship === r}
                    onPress={() =>
                      update(index, {
                        relationship: contact.relationship === r ? null : r,
                        relationshipOther: r === 'other' ? contact.relationshipOther : '',
                      })
                    }
                    testID={`contact-${index}-rel-${r}`}
                  />
                ))}
              </View>
              {contact.relationship === 'other' ? (
                <Input
                  label={t('profile.contacts.relationshipOther')}
                  value={contact.relationshipOther}
                  onChangeText={(v) => update(index, { relationshipOther: v })}
                  onBlur={() => onBlurField?.(index, 'relationship')}
                  maxLength={LIMITS.relationshipMax}
                  testID={`contact-${index}-rel-other-input`}
                />
              ) : null}
              {rowErrors.relationship ? (
                <Text variant="caption" color={colors.dangerText} testID={`contact-${index}-relationship-error`}>
                  {rowErrors.relationship}
                </Text>
              ) : null}
            </View>
          </View>
        );
      })}
      {listError ? (
        <Text variant="caption" color={colors.dangerText} testID="contacts-list-error">
          {listError}
        </Text>
      ) : null}
      {showAddButton && value.length < LIMITS.maxContacts ? (
        <Button
          title={t('profile.contacts.add')}
          variant="secondary"
          onPress={() => onChange(addContact(value))}
          testID="contacts-add"
        />
      ) : null}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    list: { gap: spacing.md + spacing.xxs },
    card: {
      backgroundColor: colors.surface,
      borderWidth: sizes.border,
      borderColor: colors.line,
      borderRadius: radius.input,
      padding: spacing.lg,
      gap: spacing.md + spacing.xxs,
    },
    cardError: { borderColor: colors.danger },
    cardHeader: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs },
    flex: { flex: 1 },
    iconButton: { width: sizes.touch, height: sizes.touch, alignItems: 'center', justifyContent: 'center' },
    relationship: { gap: spacing.sm },
    chips: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
  });
}
