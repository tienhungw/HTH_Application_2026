import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Button, Dialog, Input, Sheet, Text, toast } from '@/components/ui';
import {
  getSocialToken,
  OtpInput,
  ResendTimer,
  signOut,
  useChangePhone,
  useConfirmEmailChange,
  useDeleteAccount,
  useLinkSocial,
  useRequestEmailChange,
  useResendOtp,
  useUnlinkSocial,
  isEmail,
  isVietnamPhone,
} from '@/features/auth';
import { SosSheet, useCurrentRun } from '@/features/run';
import { useMyReports, useReport } from '@/features/social';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useSession } from '@/stores/session';
import { digitsOnly, PHONE_INPUT_MAX_LENGTH } from '@/utils/phone';
import type { ChangeEmailRequest, ChangePhoneRequest, DeleteAccountRequest, SocialProvider } from '@/features/auth';
import type { CreateReportRequest } from '@/features/social';

const providers: SocialProvider[] = ['GOOGLE', 'FACEBOOK'];

export function buildPhoneChangeRequest(
  newPhoneNumber: string,
  hasPassword: boolean,
  password: string,
  provider: SocialProvider | null,
  socialToken: string | null,
): ChangePhoneRequest {
  return {
    newPhoneNumber,
    ...(hasPassword ? { password } : provider && socialToken ? { socialProvider: provider, socialToken } : {}),
  };
}

export function buildEmailChangeRequest(
  newEmail: string,
  hasPassword: boolean,
  password: string,
  provider: SocialProvider | null,
  socialToken: string | null,
): ChangeEmailRequest {
  return {
    newEmail,
    ...(hasPassword ? { password } : provider && socialToken ? { socialProvider: provider, socialToken } : {}),
  };
}

export function buildDeleteAccountRequest(
  reason: string,
  hasPassword: boolean,
  password: string,
  provider: SocialProvider | null,
  socialToken: string | null,
): DeleteAccountRequest {
  return {
    ...(reason.trim() ? { reason: reason.trim() } : {}),
    ...(hasPassword ? { password } : provider && socialToken ? { socialProvider: provider, socialToken } : {}),
  };
}

export const canDeleteAccountDuringRun = (status: string | null | undefined) =>
  status !== 'RUNNING' && status !== 'PAUSED';
export const unlinkFailureAction = (code: unknown) => (code === 2032 ? 'set-password' : 'message');

export function ChangePhoneSheet({
  visible,
  onClose,
  onSetPassword,
  onUpdated,
}: {
  visible: boolean;
  onClose: () => void;
  onSetPassword: () => void;
  onUpdated?: () => void;
}) {
  const { t } = useTranslation();
  const account = useSession((state) => state.account);
  const change = useChangePhone();
  const [phone, setPhone] = useState('');
  const [password, setPassword] = useState('');
  const [provider, setProvider] = useState<SocialProvider | null>(null);
  const [error, setError] = useState<string | undefined>();
  const hasPassword = account?.hasPassword ?? true;
  const linked = account?.linkedProviders ?? [];
  const close = () => {
    setPhone('');
    setPassword('');
    setProvider(null);
    setError(undefined);
    onClose();
  };
  const submit = async () => {
    if (!isVietnamPhone(phone)) {
      setError(t('auth.validation.phone'));
      return;
    }
    setError(undefined);
    try {
      const socialToken = !hasPassword && provider ? await getSocialToken(provider) : null;
      if (!hasPassword && !socialToken) return;
      await change.mutateAsync(buildPhoneChangeRequest(phone, hasPassword, password, provider, socialToken));
      onUpdated?.();
      toast.show(t('profile.accountActions.phoneChanged'));
      close();
    } catch (cause) {
      const message = getErrorMessage(cause);
      if (isApiError(cause) && cause.code === 2002) setError(message);
      else toast.error(message);
    }
  };
  return (
    <Sheet visible={visible} onClose={close} title={t('profile.accountActions.changePhone')}>
      <Text variant="caption">{t('profile.accountActions.currentPhone', { phone: account?.phoneNumber ?? '—' })}</Text>
      <Input
        label={t('profile.accountActions.newPhone')}
        value={phone}
        onChangeText={(v) => setPhone(digitsOnly(v))}
        keyboardType="number-pad"
        maxLength={PHONE_INPUT_MAX_LENGTH}
        error={error}
      />
      {hasPassword ? (
        <Input label={t('profile.password.current')} value={password} onChangeText={setPassword} password />
      ) : (
        <IdentityPicker linked={linked} value={provider} onChange={setProvider} />
      )}
      {!hasPassword && linked.length === 0 ? (
        <Button title={t('profile.password.set')} variant="secondary" onPress={onSetPassword} />
      ) : null}
      <Button
        title={t('common.save')}
        onPress={() => void submit()}
        disabled={!isVietnamPhone(phone) || (hasPassword ? !password : !provider)}
        loading={change.isPending}
      />
    </Sheet>
  );
}

export function ChangeEmailSheet({
  visible,
  onClose,
  onSetPassword,
  onUpdated,
}: {
  visible: boolean;
  onClose: () => void;
  onSetPassword: () => void;
  onUpdated?: () => void;
}) {
  const { t } = useTranslation();
  const account = useSession((state) => state.account);
  const setAccount = useSession((state) => state.setAccount);
  const request = useRequestEmailChange();
  const confirm = useConfirmEmailChange();
  const resend = useResendOtp();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [provider, setProvider] = useState<SocialProvider | null>(null);
  const [otp, setOtp] = useState('');
  const [step, setStep] = useState<'request' | 'otp'>('request');
  const [wait, setWait] = useState(0);
  const [timerKey, setTimerKey] = useState(0);
  const [error, setError] = useState<string | undefined>();
  const hasPassword = account?.hasPassword ?? true;
  const linked = account?.linkedProviders ?? [];
  const close = () => {
    setEmail('');
    setPassword('');
    setProvider(null);
    setOtp('');
    setStep('request');
    setError(undefined);
    onClose();
  };
  const requestCode = async () => {
    if (!isEmail(email)) {
      setError(t('auth.validation.email'));
      return;
    }
    setError(undefined);
    try {
      const socialToken = !hasPassword && provider ? await getSocialToken(provider) : null;
      if (!hasPassword && !socialToken) return;
      const result = await request.mutateAsync(
        buildEmailChangeRequest(email.trim(), hasPassword, password, provider, socialToken),
      );
      setWait(result.resendAvailableInSeconds ?? 60);
      setTimerKey((key) => key + 1);
      setStep('otp');
    } catch (cause) {
      toast.error(getErrorMessage(cause));
    }
  };
  const resendCode = async () => {
    try {
      const result = await resend.mutateAsync({ identifier: email.trim(), purpose: 'CHANGE_EMAIL' });
      setWait(result.resendAvailableInSeconds ?? 60);
      setTimerKey((key) => key + 1);
    } catch (cause) {
      toast.error(getErrorMessage(cause));
    }
  };
  const confirmCode = async () => {
    try {
      const updated = await confirm.mutateAsync({ otp });
      setAccount(updated);
      onUpdated?.();
      toast.show(t('profile.accountActions.emailChanged'));
      close();
    } catch (cause) {
      setError(getErrorMessage(cause));
    }
  };
  return (
    <Sheet visible={visible} onClose={close} title={t('profile.accountActions.changeEmail')}>
      {step === 'request' ? (
        <>
          <Text variant="caption">{t('profile.accountActions.currentEmail', { email: account?.email ?? '—' })}</Text>
          <Input
            label={t('profile.accountActions.newEmail')}
            value={email}
            onChangeText={setEmail}
            keyboardType="email-address"
            autoCapitalize="none"
            error={error}
          />
          {hasPassword ? (
            <Input label={t('profile.password.current')} value={password} onChangeText={setPassword} password />
          ) : (
            <IdentityPicker linked={linked} value={provider} onChange={setProvider} />
          )}
          {!hasPassword && linked.length === 0 ? (
            <Button title={t('profile.password.set')} variant="secondary" onPress={onSetPassword} />
          ) : null}
          <Button
            title={t('profile.accountActions.sendOtp')}
            onPress={() => void requestCode()}
            disabled={!isEmail(email) || (hasPassword ? !password : !provider)}
            loading={request.isPending}
          />
        </>
      ) : (
        <>
          <Text>{t('profile.accountActions.otpSent', { email })}</Text>
          <OtpInput value={otp} onChange={setOtp} error={error} />
          <ResendTimer key={timerKey} seconds={wait} onResend={() => void resendCode()} sending={resend.isPending} />
          <Button
            title={t('common.confirm')}
            onPress={() => void confirmCode()}
            disabled={otp.length !== 6}
            loading={confirm.isPending}
          />
        </>
      )}
    </Sheet>
  );
}

function IdentityPicker({
  linked,
  value,
  onChange,
}: {
  linked: SocialProvider[];
  value: SocialProvider | null;
  onChange: (provider: SocialProvider) => void;
}) {
  const { t } = useTranslation();
  return (
    <>
      <Text variant="label">{t('profile.accountActions.confirmWithSocial')}</Text>
      {providers
        .filter((provider) => linked.includes(provider))
        .map((provider) => (
          <Button
            key={provider}
            title={provider}
            variant={value === provider ? 'primary' : 'secondary'}
            onPress={() => onChange(provider)}
          />
        ))}
    </>
  );
}

export function LinkedAccountsSheet({
  visible,
  onClose,
  onSetPassword,
}: {
  visible: boolean;
  onClose: () => void;
  onSetPassword: () => void;
}) {
  const { t } = useTranslation();
  const account = useSession((state) => state.account);
  const link = useLinkSocial();
  const unlink = useUnlinkSocial();
  const [removeProvider, setRemoveProvider] = useState<SocialProvider | null>(null);
  const [lastMethodError, setLastMethodError] = useState(false);
  const linked = account?.linkedProviders ?? [];
  const linkProvider = async (provider: SocialProvider) => {
    try {
      const token = await getSocialToken(provider);
      if (!token) return;
      await link.mutateAsync({ provider, token });
    } catch (cause) {
      toast.error(getErrorMessage(cause));
    }
  };
  const unlinkProvider = async () => {
    if (!removeProvider) return;
    try {
      await unlink.mutateAsync(removeProvider);
      setRemoveProvider(null);
    } catch (cause) {
      if (isApiError(cause) && unlinkFailureAction(cause.code) === 'set-password') setLastMethodError(true);
      else toast.error(getErrorMessage(cause));
    }
  };
  return (
    <>
      <Sheet visible={visible} onClose={onClose} title={t('profile.accountActions.linkedAccounts')}>
        {providers.map((provider) =>
          linked.includes(provider) ? (
            <Button
              key={provider}
              title={`${provider} · ${t('profile.accountActions.unlink')}`}
              variant="secondary"
              onPress={() => setRemoveProvider(provider)}
            />
          ) : (
            <Button
              key={provider}
              title={`${provider} · ${t('profile.accountActions.link')}`}
              variant="secondary"
              onPress={() => void linkProvider(provider)}
              loading={link.isPending}
            />
          ),
        )}
        {!account?.hasPassword ? (
          <Button title={t('profile.password.set')} variant="secondary" onPress={onSetPassword} />
        ) : null}
      </Sheet>
      <Dialog
        visible={removeProvider !== null}
        title={t('profile.accountActions.unlinkTitle')}
        message={t('profile.accountActions.unlinkMessage')}
        confirmLabel={t('profile.accountActions.unlink')}
        confirmVariant="danger-outline"
        cancelLabel={t('common.cancel')}
        onCancel={() => setRemoveProvider(null)}
        onConfirm={() => void unlinkProvider()}
      />
      <Dialog
        visible={lastMethodError}
        title={t('profile.accountActions.lastMethodTitle')}
        message={t('profile.accountActions.lastMethodMessage')}
        confirmLabel={t('profile.password.set')}
        cancelLabel={t('common.cancel')}
        onCancel={() => setLastMethodError(false)}
        onConfirm={() => {
          setLastMethodError(false);
          onSetPassword();
        }}
      />
    </>
  );
}

export function FeedbackSheet({ visible, onClose }: { visible: boolean; onClose: () => void }) {
  const { t } = useTranslation();
  const report = useReport();
  const reports = useMyReports();
  const [type, setType] = useState<'FEEDBACK' | 'COMPLAINT'>('FEEDBACK');
  const [title, setTitle] = useState('');
  const [content, setContent] = useState('');
  const submit = async () => {
    try {
      const body: CreateReportRequest = { type, title: title.trim(), content: content.trim() };
      await report.mutateAsync(body);
      setTitle('');
      setContent('');
      toast.show(t('profile.feedback.sent'));
    } catch (cause) {
      toast.error(getErrorMessage(cause));
    }
  };
  return (
    <Sheet visible={visible} onClose={onClose} title={t('profile.feedback.title')}>
      <Button
        title={t('profile.feedback.feedbackType')}
        variant={type === 'FEEDBACK' ? 'primary' : 'secondary'}
        onPress={() => setType('FEEDBACK')}
      />
      <Button
        title={t('profile.feedback.complaintType')}
        variant={type === 'COMPLAINT' ? 'primary' : 'secondary'}
        onPress={() => setType('COMPLAINT')}
      />
      <Input label={t('profile.feedback.subject')} value={title} onChangeText={setTitle} maxLength={150} />
      <Input
        label={t('profile.feedback.content')}
        value={content}
        onChangeText={setContent}
        maxLength={2000}
        multiline
      />
      <Button
        title={t('profile.feedback.send')}
        onPress={() => void submit()}
        disabled={title.trim().length < 5 || content.trim().length < 10}
        loading={report.isPending}
      />
      <Text variant="overline">{t('profile.feedback.sentList')}</Text>
      {reports.data?.items?.map((item) => (
        <Text key={item.id} variant="bodySm">
          {item.title} · {t(`profile.feedback.status.${item.status ?? 'PENDING'}`)}
        </Text>
      ))}
      {reports.isError ? <Text variant="caption">{getErrorMessage(reports.error)}</Text> : null}
    </Sheet>
  );
}

export function DeleteAccountSheet({
  visible,
  onClose,
  onSetPassword,
}: {
  visible: boolean;
  onClose: () => void;
  onSetPassword: () => void;
}) {
  const { t } = useTranslation();
  const account = useSession((state) => state.account);
  const deletion = useDeleteAccount();
  const currentRun = useCurrentRun(visible);
  const [reason, setReason] = useState('');
  const [password, setPassword] = useState('');
  const [provider, setProvider] = useState<SocialProvider | null>(null);
  const [confirm, setConfirm] = useState(false);
  const [error, setError] = useState<string | undefined>();
  const hasPassword = account?.hasPassword ?? true;
  const linked = account?.linkedProviders ?? [];
  const close = () => {
    setReason('');
    setPassword('');
    setProvider(null);
    setError(undefined);
    setConfirm(false);
    onClose();
  };
  const remove = async () => {
    if (currentRun.isPending || currentRun.isError) {
      setError(t('profile.accountActions.runStatusUnavailable'));
      return;
    }
    if (!canDeleteAccountDuringRun(currentRun.data?.status)) {
      setError(t('profile.accountActions.finishRunFirst'));
      return;
    }
    try {
      const socialToken = !hasPassword && provider ? await getSocialToken(provider) : null;
      if (!hasPassword && !socialToken) return;
      await deletion.mutateAsync(buildDeleteAccountRequest(reason, hasPassword, password, provider, socialToken));
      toast.show(t('profile.accountActions.deleted'));
      close();
      await signOut();
    } catch (cause) {
      setError(getErrorMessage(cause));
    }
  };
  return (
    <>
      <Sheet visible={visible} onClose={close} title={t('profile.accountActions.deleteTitle')}>
        <Text variant="bodySm">{t('profile.accountActions.deleteWarning')}</Text>
        <Input
          label={t('profile.accountActions.deleteReason')}
          value={reason}
          onChangeText={setReason}
          maxLength={500}
        />
        {hasPassword ? (
          <Input
            label={t('profile.password.current')}
            value={password}
            onChangeText={setPassword}
            password
            error={error}
          />
        ) : (
          <IdentityPicker linked={linked} value={provider} onChange={setProvider} />
        )}
        {!hasPassword && linked.length === 0 ? (
          <Button title={t('profile.password.set')} variant="secondary" onPress={onSetPassword} />
        ) : null}
        {error ? <Text variant="caption">{error}</Text> : null}
        <Button
          title={t('profile.accountActions.deleteTitle')}
          variant="danger-outline"
          onPress={() => setConfirm(true)}
          disabled={hasPassword ? !password : !provider}
          loading={deletion.isPending || currentRun.isPending}
        />
      </Sheet>
      <Dialog
        visible={confirm}
        title={t('profile.accountActions.deleteTitle')}
        message={t('profile.accountActions.deleteWarning')}
        confirmLabel={t('profile.accountActions.deleteConfirm')}
        confirmVariant="danger-outline"
        cancelLabel={t('common.cancel')}
        onCancel={() => setConfirm(false)}
        onConfirm={() => {
          setConfirm(false);
          void remove();
        }}
      />
    </>
  );
}

export function SosHistorySheet({ visible, onClose }: { visible: boolean; onClose: () => void }) {
  return <SosSheet visible={visible} onClose={onClose} />;
}
