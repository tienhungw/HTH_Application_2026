// Những gì route (src/app) và feature khác được dùng từ feature này
export { WelcomeScreen } from './screens/WelcomeScreen';
export { LoginScreen } from './screens/LoginScreen';
export { RegisterScreen } from './screens/RegisterScreen';
export { VerifyOtpScreen } from './screens/VerifyOtpScreen';
export { ForgotPasswordScreen } from './screens/ForgotPasswordScreen';
export { ResetPasswordScreen } from './screens/ResetPasswordScreen';
export { BootErrorScreen } from './screens/BootErrorScreen';
export {
  useSessionBootstrap,
  signOut,
  useLogout,
  useChangePassword,
  useChangePhone,
  useRequestEmailChange,
  useConfirmEmailChange,
  useLinkSocial,
  useUnlinkSocial,
  useDeleteAccount,
} from './hooks';
export { authApi } from './api';
export { OtpInput } from './components/OtpInput';
export { ResendTimer } from './components/ResendTimer';
export { isStrongPassword, passwordIssue } from './schemas';
export { isEmail, isVietnamPhone } from './schemas';
export type {
  ChangePasswordRequest,
  ChangePhoneRequest,
  ChangeEmailRequest,
  ConfirmEmailChangeRequest,
  SocialLinkRequest,
  DeleteAccountRequest,
  ResendOtpPurpose,
  SocialProvider,
} from './types';
export { useResendOtp } from './hooks';
export { ONBOARDING_ROUTES, needsPhone, resolveSessionRedirect } from './gate';
export { getSocialToken } from './social';
