import { Component, type ErrorInfo, type ReactNode } from 'react';
import { router } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { Button } from './Button';
import { Screen } from './Screen';
import { Text } from './Text';

type Props = { children: ReactNode };
type State = { failed: boolean };

export class AppErrorBoundary extends Component<Props, State> {
  state: State = { failed: false };

  static getDerivedStateFromError(): State {
    return { failed: true };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    if (__DEV__) console.error('Unhandled app render error', error, info.componentStack);
  }

  private recover = () => {
    this.setState({ failed: false }, () => router.replace('/(tabs)'));
  };

  render() {
    return this.state.failed ? <ErrorFallback onRetry={this.recover} /> : this.props.children;
  }
}

function ErrorFallback({ onRetry }: { onRetry: () => void }) {
  const { t } = useTranslation();
  return (
    <Screen>
      <Text variant="h2" accessibilityRole="header">
        {t('errors.boundaryTitle')}
      </Text>
      <Text>{t('errors.boundaryMessage')}</Text>
      <Button title={t('common.retry')} onPress={onRetry} />
    </Screen>
  );
}
