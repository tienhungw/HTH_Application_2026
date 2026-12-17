import Svg, { Circle, Path } from 'react-native-svg';
import { sizes } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';

/**
 * Icon SVG nét (path lấy từ docs/app/wireframe/*.dc.html, viewBox 24). Không dùng icon font.
 */
type Shape = { t: 'path'; d: string } | { t: 'circle'; cx: number; cy: number; r: number };
type IconDef = { stroke: number; shapes: Shape[] };

const p = (d: string): Shape => ({ t: 'path', d });
const c = (cx: number, cy: number, r: number): Shape => ({ t: 'circle', cx, cy, r });

const ICONS = {
  back: { stroke: 2, shapes: [p('M15 18l-6-6 6-6')] }, // A2
  chevronRight: { stroke: 2, shapes: [p('M9 6l6 6-6 6')] }, // C1
  close: { stroke: 2, shapes: [p('M6 6l12 12M18 6 6 18')] }, // C2
  eye: { stroke: 1.8, shapes: [p('M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z'), c(12, 12, 3)] }, // A2
  eyeOff: {
    stroke: 1.8,
    shapes: [p('M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z'), c(12, 12, 3), p('M4 4l16 16')],
  },
  home: { stroke: 1.8, shapes: [p('M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z')] }, // TabBar
  friends: {
    stroke: 1.8,
    shapes: [
      c(9, 8, 3.5),
      p('M2.5 20c.6-3.4 3.2-5.5 6.5-5.5s5.9 2.1 6.5 5.5'),
      p('M16 4.6a3.5 3.5 0 0 1 0 6.8M18 14.8c1.9.7 3.2 2.5 3.5 5.2'),
    ],
  }, // TabBar
  run: { stroke: 2, shapes: [c(6, 18, 2), c(18, 6, 2), p('M8 18h7a3 3 0 0 0 0-6H9a3 3 0 0 1 0-6h7')] }, // TabBar
  clubs: { stroke: 1.8, shapes: [p('M5 21V4'), p('M5 4h12l-2.5 4L17 12H5')] }, // TabBar
  profile: { stroke: 1.8, shapes: [c(12, 8, 4), p('M4 21c.8-4 4-6.5 8-6.5s7.2 2.5 8 6.5')] }, // TabBar
  qr: {
    stroke: 1.8,
    shapes: [
      p('M4 8V5a1 1 0 0 1 1-1h3M16 4h3a1 1 0 0 1 1 1v3M20 16v3a1 1 0 0 1-1 1h-3M8 20H5a1 1 0 0 1-1-1v-3'),
      p('M9 9h2v2H9zM13 13h2v2h-2zM13 9h2M9 15h2'),
    ],
  }, // B4
  edit: { stroke: 1.8, shapes: [p('M4 20h4L19 9l-4-4L4 16z')] }, // B3
  check: { stroke: 2.4, shapes: [p('M5 12l5 5 9-10')] }, // D1
  plus: { stroke: 2, shapes: [p('M12 5v14M5 12h14')] },
  trash: { stroke: 1.8, shapes: [p('M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3')] },
  star: { stroke: 1.8, shapes: [p('M12 3.5l2.6 5.3 5.9.9-4.3 4.1 1 5.8-5.2-2.7-5.2 2.7 1-5.8-4.3-4.1 5.9-.9z')] },
  // Thiết bị đeo (D17: không dùng icon Bluetooth): mặt đồng hồ + dây
  watch: {
    stroke: 1.8,
    shapes: [
      p('M8 7h8a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2z'),
      p('M9 7l1-4h4l1 4M9 17l1 4h4l1-4'),
      p('M12 10v2l1.5 1.5'),
    ],
  },
  camera: { stroke: 1.8, shapes: [p('M4 8h3l2-3h6l2 3h3v11H4z'), c(12, 13, 3.5)] },
  lock: { stroke: 1.8, shapes: [p('M6 11h12v9H6z'), p('M8.5 11V8a3.5 3.5 0 0 1 7 0v3')] },
  chevronDown: { stroke: 2, shapes: [p('M6 9l6 6 6-6')] },
  // Về vị trí của tôi: tâm ngắm
  locate: { stroke: 1.8, shapes: [c(12, 12, 6), c(12, 12, 1.5), p('M12 2v4M12 18v4M2 12h4M18 12h4')] },
  minus: { stroke: 2, shapes: [p('M5 12h14')] },
  filter: { stroke: 1.8, shapes: [p('M4 5h16l-6 7.5V19l-4 2v-8.5z')] }, // bộ lọc sự kiện
  share: { stroke: 1.8, shapes: [p('M14 5l6 6-6 6'), p('M20 11H10a6 6 0 0 0-6 6v2')] }, // chia sẻ sự kiện
  chart: { stroke: 1.8, shapes: [p('M5 20v-7M12 20V5M19 20v-10M3 20h18')] },
  clipboard: { stroke: 1.8, shapes: [p('M9 4h6v3H9z'), p('M9 5H6v16h12V5h-3'), p('M9 12h6M9 16h4')] },
  settings: {
    stroke: 1.8,
    shapes: [
      c(12, 12, 3),
      p(
        'M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z',
      ),
    ],
  },
  user: { stroke: 1.8, shapes: [c(12, 12, 9), c(12, 10, 3), p('M6.2 18.4c1.3-2 3.4-3.2 5.8-3.2s4.5 1.2 5.8 3.2')] },
  userCog: {
    stroke: 1.8,
    shapes: [
      c(10, 9, 3.5),
      p('M3.5 20c.7-3.5 3.3-5.5 6.5-5.5 1 0 1.9.2 2.7.5'),
      c(18, 17, 2),
      p('M18 13.5v1.5M18 19v1.5M14.5 17H16M20 17h1.5'),
    ],
  },
  link: {
    stroke: 1.8,
    shapes: [
      p('M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1'),
      p('M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1'),
    ],
  },
  globe: {
    stroke: 1.8,
    shapes: [
      c(12, 12, 9),
      p('M3 12h18'),
      p('M12 3c2.5 2.7 3.8 5.7 3.8 9s-1.3 6.3-3.8 9c-2.5-2.7-3.8-5.7-3.8-9S9.5 5.7 12 3z'),
    ],
  },
  headset: {
    stroke: 1.8,
    shapes: [p('M4 15v-3a8 8 0 0 1 16 0v3'), p('M4 14h3v6H5a1 1 0 0 1-1-1zM20 14h-3v6h2a1 1 0 0 0 1-1z')],
  },
  book: { stroke: 1.8, shapes: [p('M5 4h11a2 2 0 0 1 2 2v14H7a2 2 0 0 1-2-2z'), p('M5 18a2 2 0 0 1 2-2h11')] },
  shield: { stroke: 1.8, shapes: [p('M12 3l7 3v5c0 4.5-3 8.3-7 10-4-1.7-7-5.5-7-10V6z'), p('M9 12l2 2 4-4')] },
  moon: { stroke: 1.8, shapes: [p('M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z')] },
  logout: { stroke: 1.8, shapes: [p('M9 4H5v16h4'), p('M14 8l4 4-4 4'), p('M18 12H9')] },
  phone: {
    stroke: 1.8,
    shapes: [p('M5 4h3l2 5-2.5 1.5a11 11 0 0 0 6 6L15 14l5 2v3a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2')],
  },
  heart: { stroke: 1.8, shapes: [p('M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z')] },
  medal: { stroke: 1.8, shapes: [c(12, 15, 5), p('M8.5 11 6 3h4l2 5 2-5h4l-2.5 8')] },
  mail: { stroke: 1.8, shapes: [p('M3 6h18v12H3z'), p('M3.5 6.5 12 13l8.5-6.5')] }, // A1 Đăng nhập bằng Email
  chat: { stroke: 1.8, shapes: [p('M4 5h16v11H9l-5 4z')] }, // C1
  search: { stroke: 1.8, shapes: [c(11, 11, 7), p('M20 20l-4-4')] }, // C1
  mic: {
    stroke: 1.8,
    shapes: [p('M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z'), p('M5 11a7 7 0 0 0 14 0M12 18v3')],
  }, // F3
  image: { stroke: 1.8, shapes: [p('M4 5h16v14H4z'), c(9, 10, 1.6), p('M4 17l5-5 4 4 3-3 4 4')] }, // F3
  send: { stroke: 1.8, shapes: [p('M4 12l16-8-6 16-2.5-6.5z'), p('M11.5 13.5 20 4')] }, // F3
  play: { stroke: 1.8, shapes: [p('M8 5v14l11-7z')] },
  pause: { stroke: 2, shapes: [p('M8 5v14M16 5v14')] },
  bell: { stroke: 1.8, shapes: [p('M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15z'), p('M10 20a2 2 0 0 0 4 0')] }, // C1
  calendar: {
    stroke: 1.8,
    shapes: [p('M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z'), p('M3 10h18M8 3v4M16 3v4')],
  }, // C1
} satisfies Record<string, IconDef>;

export type IconName = keyof typeof ICONS;

export type IconProps = { name: IconName; size?: number; color?: string };

export function Icon({ name, size = sizes.icon, color }: IconProps) {
  const { colors: activeColors } = useTheme();
  const iconColor = color ?? activeColors.ink;
  const def: IconDef = ICONS[name];
  return (
    <Svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      accessibilityElementsHidden
      importantForAccessibility="no-hide-descendants"
    >
      {def.shapes.map((s, i) =>
        s.t === 'path' ? (
          <Path
            key={i}
            d={s.d}
            fill="none"
            stroke={iconColor}
            strokeWidth={def.stroke}
            strokeLinecap="round"
            strokeLinejoin="round"
          />
        ) : (
          <Circle key={i} cx={s.cx} cy={s.cy} r={s.r} fill="none" stroke={iconColor} strokeWidth={def.stroke} />
        ),
      )}
    </Svg>
  );
}
