import { useCallback, useState } from 'react';
import { router, useFocusEffect } from 'expo-router';
import { ScrollView, StyleSheet, useWindowDimensions, View } from 'react-native';
import { setStatusBarStyle } from 'expo-status-bar';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import Svg, { Circle, Defs, LinearGradient, Path, Rect, Stop } from 'react-native-svg';
import { useTranslation } from 'react-i18next';
import { Icon, Text } from '@/components/ui';
import { brandColors, fonts, fontSizes, radius, spacing } from '@/constants/theme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useTheme } from '@/hooks/useTheme';
import { AuthMethodButton, FacebookLogo, FormError, GoogleLogo, OrDivider, TextLink } from '../components/AuthParts';
import { useSocialLogin } from '../hooks';
import { socialErrorMessage } from '../social';
import { isProviderHidden, useAuthStore } from '../store';
import { AuthError, type SocialProvider } from '../types';

/**
 * A1 Màn chào: nền lam phía trên, tấm trắng bo góc chứa "VataS xin chào!", các cách đăng nhập (Google, Facebook →
 * POST /auth/social; Email → A2), link "Đăng ký ngay" → A3 và dòng điều khoản ở đáy.
 * Đăng nhập MXH thành công: _layout tự chuyển theo session.status như ở A2.
 */
export function WelcomeScreen() {
  const styles = useStyles();
  const { colors, isDark } = useTheme();
  const { t } = useTranslation();
  const insets = useSafeAreaInsets();
  const { height } = useWindowDimensions();
  const heroHeight = Math.round(Math.min(Math.max(height * 0.28, 180), 260));

  const social = useSocialLogin();
  const providerFailures = useAuthStore((s) => s.providerFailures);
  const markProviderDisabled = useAuthStore((s) => s.markProviderDisabled);
  const [pending, setPending] = useState<SocialProvider | null>(null);
  const [formError, setFormError] = useState<string | null>(null);

  const onSocial = async (provider: SocialProvider) => {
    setFormError(null);
    setPending(provider);
    try {
      await social.mutateAsync(provider);
    } catch (e) {
      if (isApiError(e) && e.code === AuthError.SOCIAL_PROVIDER_DISABLED) {
        markProviderDisabled(provider);
      }
      setFormError(socialErrorMessage(provider, e) ?? getErrorMessage(e));
    } finally {
      setPending(null);
    }
  };

  // Chữ thanh trạng thái trắng trên nền lam chỉ khi đang ở màn này; rời màn thì trả lại theo giao diện sáng/tối.
  useFocusEffect(
    useCallback(() => {
      setStatusBarStyle('light');
      return () => setStatusBarStyle(isDark ? 'light' : 'dark');
    }, [isDark]),
  );

  const busy = social.isPending;
  return (
    <View style={[styles.root, { backgroundColor: colors.surface }]}>
      <View style={[styles.hero, { height: heroHeight + radius.sheet }]}>
        <HeroBackground />
      </View>
      <ScrollView
        style={styles.flex}
        contentContainerStyle={[styles.scroll, { paddingTop: heroHeight }]}
        bounces={false}
        showsVerticalScrollIndicator={false}
      >
        <View style={[styles.sheet, { paddingBottom: insets.bottom + spacing.xl }]}>
          <Text style={styles.greeting} accessibilityRole="header">
            {t('auth.welcome.greeting')}
          </Text>
          <Text style={styles.subtitle}>{t('auth.welcome.chooseMethod')}</Text>

          <View style={styles.methods}>
            {isProviderHidden(providerFailures, 'GOOGLE') ? null : (
              <AuthMethodButton
                title={t('auth.welcome.google')}
                icon={<GoogleLogo />}
                disabled={busy}
                loading={pending === 'GOOGLE'}
                onPress={() => onSocial('GOOGLE')}
                testID="welcome-google"
              />
            )}
            {isProviderHidden(providerFailures, 'FACEBOOK') ? null : (
              <AuthMethodButton
                title={t('auth.welcome.facebook')}
                icon={<FacebookLogo />}
                disabled={busy}
                loading={pending === 'FACEBOOK'}
                onPress={() => onSocial('FACEBOOK')}
                testID="welcome-facebook"
              />
            )}
            <FormError message={formError} />
            <View style={styles.divider}>
              <OrDivider label={t('auth.welcome.or')} />
            </View>
            <AuthMethodButton
              title={t('auth.welcome.email')}
              icon={<Icon name="mail" size={30} color={colors.ink} />}
              disabled={busy}
              onPress={() => router.push('/(auth)/login')}
              testID="welcome-login"
            />
          </View>

          <View style={styles.registerRow}>
            <Text style={styles.registerText}>{t('auth.welcome.noAccount')} </Text>
            <TextLink size={fontSizes.lg} onPress={() => router.push('/(auth)/register')} testID="welcome-register">
              {t('auth.welcome.registerNow')}
            </TextLink>
          </View>

          <View style={styles.flex} />
          <Text style={styles.terms}>
            {t('auth.welcome.termsPrefix')}
            <Text style={[styles.terms, styles.termsLink]}>{t('auth.welcome.terms')}</Text>
            {t('auth.welcome.and')}
            <Text style={[styles.terms, styles.termsLink]}>{t('auth.welcome.privacy')}</Text>
            {t('auth.welcome.termsSuffix')}
          </Text>
        </View>
      </ScrollView>
    </View>
  );
}

/** Nền lam chuyển sắc + vài đường cong mờ gợi tuyến chạy (chỉ trang trí). */
function HeroBackground() {
  return (
    <Svg width="100%" height="100%" viewBox="0 0 400 300" preserveAspectRatio="xMidYMid slice">
      <Defs>
        <LinearGradient id="hero" x1="0" y1="0" x2="1" y2="1">
          <Stop offset="0" stopColor={brandColors.heroTop} />
          <Stop offset="1" stopColor={brandColors.heroBottom} />
        </LinearGradient>
      </Defs>
      <Rect x={0} y={0} width={400} height={300} fill="url(#hero)" />
      <Path
        d="M-20 210 C 60 150, 140 250, 230 170 S 360 90, 430 140"
        fill="none"
        stroke={brandColors.heroShape}
        strokeWidth={34}
        strokeLinecap="round"
      />
      <Path
        d="M250 -20 C 230 60, 330 90, 300 170"
        fill="none"
        stroke={brandColors.heroShape}
        strokeWidth={22}
        strokeLinecap="round"
      />
      <Circle cx={340} cy={60} r={70} fill={brandColors.heroShape} />
      <Circle cx={40} cy={40} r={30} fill={brandColors.heroShape} />
    </Svg>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    root: { flex: 1 },
    flex: { flex: 1 },
    hero: { position: 'absolute', top: 0, left: 0, right: 0, overflow: 'hidden' },
    scroll: { flexGrow: 1 },
    sheet: {
      flexGrow: 1,
      backgroundColor: colors.surface,
      borderTopLeftRadius: radius.sheet,
      borderTopRightRadius: radius.sheet,
      paddingHorizontal: spacing.xxl + spacing.xs,
      paddingTop: spacing.xxxl,
    },
    greeting: {
      fontFamily: fonts.bold,
      fontSize: fontSizes.greeting,
      lineHeight: fontSizes.greeting * 1.3,
      color: colors.ink,
    },
    subtitle: {
      marginTop: spacing.sm,
      fontFamily: fonts.regular,
      fontSize: fontSizes.lg,
      lineHeight: fontSizes.lg * 1.4,
      color: colors.muted,
    },
    methods: { marginTop: spacing.xxxl, gap: spacing.lg },
    divider: { marginVertical: spacing.md },
    registerRow: {
      marginTop: spacing.xl,
      flexDirection: 'row',
      justifyContent: 'center',
      alignItems: 'center',
      flexWrap: 'wrap',
    },
    registerText: { fontFamily: fonts.regular, fontSize: fontSizes.lg, color: colors.muted },
    terms: {
      marginTop: spacing.xxl,
      fontFamily: fonts.regular,
      fontSize: fontSizes.sm,
      lineHeight: fontSizes.sm * 1.5,
      color: colors.muted,
    },
    termsLink: { color: colors.primary, textDecorationLine: 'underline' },
  });
}
