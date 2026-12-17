import { Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { fonts, fontSizes, radius, sizes } from '@/constants/theme';
import { Icon, type IconName } from './Icon';
import { Text } from './Text';
import { useTheme } from '@/hooks/useTheme';

/**
 * Thanh tab dưới (docs/app/wireframe/TabBar.dc.html): cao 72, nền trắng, viền trên line, 5 cột đều nhau.
 * 4 tab icon 24 + chữ 12: đang chọn màu primary chữ 600, còn lại muted chữ 400. Nút Chạy ở giữa: ô vuông 60 × 48 bo 14
 * nền ink, icon trắng 26, không có chữ.
 */
export type TabKey = 'index' | 'friends' | 'clubs' | 'profile';

const TABS: { key: TabKey; label: string; icon: IconName }[] = [
  { key: 'index', label: 'tabs.home', icon: 'home' },
  { key: 'friends', label: 'tabs.friends', icon: 'friends' },
  { key: 'clubs', label: 'tabs.clubs', icon: 'clubs' },
  { key: 'profile', label: 'tabs.profile', icon: 'profile' },
];

export type TabBarProps = {
  /** Tab đang chọn (tên route). Đang ở màn không thuộc 4 tab (ví dụ run) thì không tab nào sáng. */
  active: string;
  onTabPress: (key: TabKey) => void;
  onRunPress: () => void;
  bottomInset?: number;
};

export function TabBar({ active, onTabPress, onRunPress, bottomInset = 0 }: TabBarProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const renderTab = (tab: (typeof TABS)[number]) => {
    const selected = tab.key === active;
    const color = selected ? colors.primary : colors.muted;
    return (
      <Pressable
        key={tab.key}
        testID={`tab-${tab.key}`}
        accessibilityRole="tab"
        accessibilityState={{ selected }}
        accessibilityLabel={t(tab.label)}
        onPress={() => onTabPress(tab.key)}
        style={styles.cell}
      >
        <Icon name={tab.icon} color={color} />
        <Text style={[styles.label, { color, fontFamily: selected ? fonts.semibold : fonts.regular }]}>
          {t(tab.label)}
        </Text>
      </Pressable>
    );
  };

  return (
    <View
      accessibilityRole="tablist"
      accessibilityLabel={t('tabs.navigation')}
      style={[styles.bar, { height: sizes.tabBar + bottomInset, paddingBottom: bottomInset }]}
    >
      {TABS.slice(0, 2).map(renderTab)}
      <View style={styles.cell}>
        <Pressable
          testID="tab-run"
          accessibilityRole="button"
          accessibilityLabel={t('tabs.startRun')}
          onPress={onRunPress}
          style={({ pressed }) => [styles.run, pressed && styles.runPressed]}
        >
          <Icon name="run" size={sizes.icon + 2} color={colors.white} />
        </Pressable>
      </View>
      {TABS.slice(2).map(renderTab)}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    bar: {
      flexDirection: 'row',
      alignItems: 'center',
      backgroundColor: colors.surface,
      borderTopWidth: sizes.border,
      borderTopColor: colors.line,
    },
    cell: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 3, minHeight: sizes.touch },
    label: { fontSize: fontSizes.xs },
    run: {
      width: sizes.tabRunWidth,
      height: sizes.tabRunHeight,
      borderRadius: radius.card,
      backgroundColor: colors.ink,
      alignItems: 'center',
      justifyContent: 'center',
    },
    runPressed: { backgroundColor: colors.ink2 },
  });
}
