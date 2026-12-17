/** Tên tiếng Việt cho các enum của backend. Không có trong bảng → hiện nguyên mã. */
export const LABELS = {
  accountStatus: { ACTIVE: 'Hoạt động', LOCKED: 'Đã khóa', PENDING_VERIFICATION: 'Chờ xác minh', DELETED: 'Đã xóa' },
  gender: { MALE: 'Nam', FEMALE: 'Nữ', OTHER: 'Khác', UNKNOWN: 'Chưa khai báo' },
  age: { UNDER_18: 'Dưới 18', '18_24': '18–24', '25_34': '25–34', '35_44': '35–44', '45_54': '45–54', '55_PLUS': '55+', UNKNOWN: 'Chưa khai báo' },
  finishReason: { AUTO_ARRIVED: 'Tự kết thúc khi về đích', MANUAL: 'Người chạy tự kết thúc', AUTO_ABANDONED: 'Tự đóng (bỏ dở)', ACCOUNT_DELETED: 'Tài khoản bị xóa' },
  alertOutcome: { MISSED: 'Không phản hồi', ACKNOWLEDGED: 'Đã xác nhận ổn', RUN_ENDED: 'Buổi chạy kết thúc', OPEN: 'Đang mở' },
  sosSource: { MANUAL: 'Người chạy bấm SOS', AUTO_HEART_RATE: 'Tự động theo nhịp tim' },
  integrityReason: {
    IMPOSSIBLE_TRAVEL: 'Di chuyển bất khả thi',
    SUSTAINED_HIGH_SPEED: 'Tốc độ cao kéo dài',
    SPEED_HEART_RATE_MISMATCH: 'Tốc độ lệch nhịp tim',
    FREQUENT_JUMPS: 'Nhảy vị trí liên tục',
    UNREALISTIC_PACE: 'Pace phi thực tế',
  },
  integrityStatus: { SUSPECTED: 'Chờ xem xét', CLEARED: 'Hợp lệ', CONFIRMED_CHEAT: 'Gian lận', CLEAN: 'Sạch' },
  runStatus: { RUNNING: 'Đang chạy', PAUSED: 'Tạm dừng', FINISHED: 'Đã kết thúc', DISCARDED: 'Đã hủy' },
  clubStatus: { ACTIVE: 'Hoạt động', SUSPENDED: 'Tạm đình chỉ', DELETED: 'Đã xóa' },
  visibility: { PUBLIC: 'Công khai', PRIVATE: 'Riêng tư' },
  requestStatus: { PENDING: 'Chờ duyệt', APPROVED: 'Đã duyệt', REJECTED: 'Từ chối', CANCELLED: 'Đã hủy' },
  eventStatus: { PENDING_APPROVAL: 'Chờ duyệt', PUBLISHED: 'Đã công bố', REJECTED: 'Bị từ chối', CANCELLED: 'Đã hủy', EXPIRED: 'Hết hạn duyệt' },
  eventType: { DISTANCE_CHALLENGE: 'Thử thách quãng đường', FASTEST_TIME: 'Thời gian nhanh nhất' },
  eventPhase: { UPCOMING: 'Sắp diễn ra', ONGOING: 'Đang diễn ra', ENDED: 'Đã kết thúc' },
  reportStatus: { PENDING: 'Chờ xử lý', IN_PROGRESS: 'Đang xử lý', RESOLVED: 'Đã giải quyết', REJECTED: 'Từ chối' },
  reportType: { FEEDBACK: 'Góp ý', COMPLAINT: 'Khiếu nại', REPORT_USER: 'Báo cáo người dùng', REPORT_MESSAGE: 'Báo cáo tin nhắn', REPORT_CLUB: 'Báo cáo CLB' },
  lifecycle: { PAIRED: 'Đã ghép', AVAILABLE: 'Chưa ghép', DISABLED: 'Vô hiệu hóa' },
  connection: { ONLINE: 'Trực tuyến', OFFLINE: 'Ngoại tuyến' },
  routeType: { LOOP: 'Tuyến vòng', ONE_WAY: 'Tuyến một chiều' },
  ratingTag: {
    SCENIC: 'Cảnh đẹp', SAFE: 'An toàn', QUIET: 'Yên tĩnh', GOOD_SURFACE: 'Mặt đường tốt', WELL_LIT: 'Đủ ánh sáng', SHADY: 'Nhiều bóng mát',
    CROWDED: 'Đông người', HEAVY_TRAFFIC: 'Xe cộ đông', POLLUTED: 'Ô nhiễm', POOR_SURFACE: 'Mặt đường xấu', DARK: 'Thiếu ánh sáng', CONFUSING_ROUTE: 'Tuyến khó theo',
  },
  jobStatus: { PROMOTED: 'Đã thay mô hình mới', SUCCEEDED: 'Thành công', ACTIVATED: 'Đã kích hoạt', SKIPPED: 'Bỏ qua (chưa đủ ngưỡng)', FAILED: 'Thất bại', RUNNING: 'Đang chạy', REJECTED: 'Không đạt chất lượng' },
  jobTrigger: { MANUAL: 'Admin chạy tay', SCHEDULED: 'Lịch 02:00', SCHEDULE: 'Lịch 02:00' },
  versionStatus: { ACTIVE: 'Đang dùng', RETIRED: 'Đã thay', REJECTED: 'Bị loại' },
  deviceEvent: {
    PAIRED: 'Ghép tài khoản', UNPAIRED: 'Gỡ tài khoản', ONLINE: 'Kết nối', OFFLINE: 'Mất kết nối', DISABLED: 'Bị vô hiệu hóa', ENABLED: 'Bật lại',
    PAIRING_REJECTED_LIMIT: 'Từ chối ghép (đủ chỗ)', SESSION_STARTED: 'Bắt đầu dùng', SESSION_ENDED: 'Kết thúc dùng', LOCATION_ANOMALY: 'Vị trí bất thường',
  },
  deviceReason: {
    USER_REQUEST: 'Người dùng yêu cầu', ADMIN_REQUEST: 'Admin thao tác', ACCOUNT_DELETED: 'Tài khoản bị xóa', MQTT_CONNECTED: 'Kết nối MQTT',
    LAST_WILL: 'Mất kết nối đột ngột', HEARTBEAT_TIMEOUT: 'Quá hạn nhịp tim thiết bị', SERVICE_RESTART: 'Khởi động lại dịch vụ',
    PAIRING_LIMIT: 'Đã đủ số tài khoản', DEVICE_DISABLED: 'Thiết bị bị vô hiệu hóa',
  },
  articleStatus: { DRAFT: 'Bản nháp', PUBLISHED: 'Đã đăng' },
};

export const label = (group, key) => LABELS[group]?.[key] ?? (key === null || key === undefined ? '—' : String(key));

/** Mức trạng thái (luôn hiển thị kèm biểu tượng + chữ, không dùng màu đơn thuần). */
const TONES = {
  ACTIVE: 'good', PUBLISHED: 'good', RESOLVED: 'good', APPROVED: 'good', ONLINE: 'good', CLEARED: 'good', SUCCEEDED: 'good', ACTIVATED: 'good',
  FINISHED: 'good', PAIRED: 'good', PROMOTED: 'good', ENABLED: 'good', SESSION_STARTED: 'good',
  DRAFT: 'neutral', SKIPPED: 'neutral', RETIRED: 'neutral',
  LOCATION_ANOMALY: 'serious', PAIRING_REJECTED_LIMIT: 'warning', OFFLINE: 'neutral',
  PENDING: 'warning', PENDING_APPROVAL: 'warning', PENDING_VERIFICATION: 'warning', IN_PROGRESS: 'warning', SUSPECTED: 'warning', RUNNING: 'warning', PAUSED: 'warning',
  SUSPENDED: 'serious', LOCKED: 'serious', DISABLED: 'serious',
  DELETED: 'critical', REJECTED: 'critical', CONFIRMED_CHEAT: 'critical', FAILED: 'critical',
};
export const toneOf = (key) => TONES[key] ?? 'neutral';

/** Tùy chọn cho ô chọn từ bảng nhãn enum, có mục "tất cả" (giá trị rỗng) đầu tiên. */
export const enumOptions = (allText, labels, omit = []) => [['', allText], ...Object.entries(labels).filter(([k]) => !omit.includes(k))];
