/**
 * Giao diện nền VataS: giá trị lấy từ docs/app/wireframe/Guide.dc.html (và TabBar.dc.html).
 * MỌI màu, cỡ chữ, bo góc, khoảng cách trong app lấy từ file này (MOBILE_STRUCTURE.md mục 4.6), không ghi cứng.
 */

export const colors = {
  primary: '#2D5BE3', // nút chính, link, chỉ số km, tab đang chọn
  primaryDark: '#1F45B8', // link khi nhấn, chữ trên nền lam nhạt
  primarySoft: '#EAF0FD', // tag "Tích lũy km", "Phó nhóm"
  ink: '#111827', // chữ chính, nút Chạy ở giữa thanh tab
  ink2: '#374151', // chữ thân phụ
  muted: '#6B7280', // chữ phụ, tab chưa chọn
  paper: '#FFFFFF', // nền màn hình (trắng)
  surface: '#FFFFFF', // nền thẻ, ô nhập, thanh tab
  line: '#E5E7EB', // đường kẻ, viền thanh tab
  inputBorder: '#D1D5DB', // viền ô nhập, nút phụ
  disabledBg: '#F3F4F6', // nền nút bị vô hiệu
  disabledText: '#9CA3AF', // chữ nút bị vô hiệu
  chip: '#F3F4F6', // nền tag "Thành viên" (Guide)
  success: '#1B7A44', // đang chạy, chỉ số số buổi
  successSoft: '#E5F2EA',
  successText: '#145A33',
  online: '#22A05A', // chấm online
  offline: '#A8A49B', // chấm offline (không dùng đỏ cho ngoại tuyến)
  gold: '#F5B841', // tạm dừng, Trưởng nhóm
  goldText: '#3D2600',
  warn: '#9A5800',
  warnSoft: '#FBF0DD', // tag "Đang xem xét"
  warnText: '#5C3500',
  danger: '#C4291C', // CHỈ cho nhịp tim cao, SOS, lỗi, xóa
  dangerSoft: '#FBE9E7',
  dangerText: '#8F1C14',
  orange: '#E8590C', // chỉ số "tuần này"
  orangeSoft: '#FDE9DC', // tag "Thi đấu cự ly"
  orangeText: '#9A3D00',
  purple: '#6D3FC4', // chỉ số kcal
  purpleSoft: '#EFE8FB', // tag "Sắp diễn ra"
  purpleText: '#4B2A8F',
  white: '#FFFFFF',
  onDarkSoft: 'rgba(255,255,255,0.18)', // vòng tròn sau dấu ✓ trên khối xanh (D1)
  alertRed: '#B3241A', // nền hộp thoại cảnh báo nhịp tim (HrAlert)
  alertTextSoft: '#FFE3DF', // chữ phụ trên nền alertRed
  onAlertTrack: 'rgba(255,255,255,0.3)', // rãnh thanh đếm ngược trên nền đỏ
  onAlertDivider: 'rgba(255,255,255,0.35)',
  pillEnded: 'rgba(55,65,81,0.85)', // nhãn "Đã kết thúc" trên ảnh bìa sự kiện
  pillOnLight: 'rgba(255,255,255,0.9)', // nền nút tròn trên ảnh bìa
} as const;

export type ColorName = keyof typeof colors;

/** Màu thương hiệu bên ngoài (logo Google/Facebook) và dải nền lam màn chào (A1). */
export const brandColors = {
  googleBlue: '#4285F4',
  googleRed: '#EA4335',
  googleYellow: '#FBBC05',
  googleGreen: '#34A853',
  facebook: '#1877F2',
  heroTop: '#5B8DF6', // đầu dải nền lam màn chào
  heroBottom: '#2D5BE3', // cuối dải = primary
  heroShape: 'rgba(255,255,255,0.12)', // hình trang trí trên nền lam
} as const;

/** Màu vạch trái của thẻ số liệu: mỗi chỉ số một màu cố định (APP_SPEC U3). */
export const kpiColors = {
  km: colors.primary,
  week: colors.orange,
  sessions: colors.success,
  kcal: colors.purple,
} as const;

export const radius = {
  input: 12, // nút và ô nhập
  card: 14,
  cardLg: 18,
  sheet: 28, // tấm trắng bo trên màn chào (A1)
  sm: 10, // ô màu trong Guide
  pill: 999,
} as const;

/** Khoảng cách theo bội số 4; lề màn 20. */
export const spacing = {
  xxs: 2,
  xs: 4,
  sm: 8,
  md: 12,
  lg: 16,
  xl: 20,
  xxl: 24,
  xxxl: 32,
  screen: 20,
} as const;

export const sizes = {
  button: 50, // nút 50–52
  buttonLg: 52,
  input: 52,
  touch: 44, // vùng chạm tối thiểu
  header: 56,
  tabBar: 72,
  tabRunWidth: 60, // nút Chạy giữa thanh tab (TabBar)
  tabRunHeight: 48,
  icon: 24,
  iconSm: 20,
  kpiBar: 6, // vạch trái thẻ số liệu
  dot: 10, // chấm online/offline (Guide)
  avatar: 44,
  avatarLg: 64, // ảnh đại diện trang cá nhân (H1)
  border: 1,
  borderStrong: 1.5,
  borderDanger: 2, // nút SOS / danger-outline
} as const;

export const fonts = {
  // Chữ thường: Be Vietnam Pro
  regular: 'BeVietnamPro_400Regular',
  medium: 'BeVietnamPro_500Medium',
  semibold: 'BeVietnamPro_600SemiBold',
  bold: 'BeVietnamPro_700Bold',
  // Số liệu: Barlow Condensed
  numberSemi: 'BarlowCondensed_600SemiBold',
  number: 'BarlowCondensed_700Bold',
} as const;

/** Cỡ chữ: 12/13/14/15/16/18/20/24/28; số lớn 26–128. */
export const fontSizes = {
  xs: 12,
  sm: 13,
  base: 14,
  md: 15,
  lg: 16,
  xl: 18,
  xxl: 20,
  h2: 24,
  h1: 28,
  numSm: 26,
  numMd: 36, // thẻ số liệu (Guide)
  numLg: 56, // số kèm đơn vị (Guide "5,24 km")
  numXl: 96,
  numHero: 128,
  numBrand: 88, // chữ "VataS" màn chào (A1)
  greeting: 30, // "VataS xin chào!" (A1)
} as const;

/** Bóng nhẹ cho thẻ: rgba(21,24,30,0.08), 0 1px 3px. */
export const shadows = {
  card: {
    shadowColor: colors.ink,
    shadowOpacity: 0.08,
    shadowRadius: 3,
    shadowOffset: { width: 0, height: 1 },
    elevation: 1,
  },
} as const;

/** Lớp phủ tối phía sau Sheet / Dialog. */
export const overlay = 'rgba(21,24,30,0.45)';

export const theme = { colors, brandColors, kpiColors, radius, spacing, sizes, fonts, fontSizes, shadows, overlay };
export default theme;
