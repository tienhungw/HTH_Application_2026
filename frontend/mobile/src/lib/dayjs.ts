import dayjs from 'dayjs';
import 'dayjs/locale/vi';
import 'dayjs/locale/en';
import utc from 'dayjs/plugin/utc';
import timezone from 'dayjs/plugin/timezone';
import relativeTime from 'dayjs/plugin/relativeTime';

/**
 * dayjs: locale tiếng Việt, relativeTime ("5 phút trước"), giờ server là UTC (ISO-8601), hiển thị theo Asia/Ho_Chi_Minh.
 */
export const APP_TIMEZONE = 'Asia/Ho_Chi_Minh';

dayjs.extend(utc);
dayjs.extend(timezone);
dayjs.extend(relativeTime);
dayjs.locale('vi');
dayjs.tz.setDefault(APP_TIMEZONE);

/**
 * Giờ Việt Nam cố định UTC+7 (không có giờ mùa hè). Plugin timezone của dayjs dựa vào Intl.DateTimeFormat (formatToParts
 * theo timeZone), trên Hermes / Android cho ra "Invalid Date" → đổi .tz() thành dịch lệch cố định +7 giờ, không cần Intl.
 * Chỉ dùng múi Asia/Ho_Chi_Minh trong app nên cách này đúng cho mọi lời gọi .tz() / .tz(APP_TIMEZONE).
 */
const VN_OFFSET_MINUTES = 7 * 60;
type DayjsWithTz = dayjs.Dayjs & { tz: (timezone?: string, keepLocalTime?: boolean) => dayjs.Dayjs };
(dayjs.prototype as DayjsWithTz).tz = function vnTz(this: dayjs.Dayjs) {
  return this.utcOffset(VN_OFFSET_MINUTES);
};

export function setDayjsLocale(language: 'vi' | 'en'): void {
  dayjs.locale(language);
}

export const dateFormat = (): string => (dayjs.locale() === 'en' ? 'MM/DD/YYYY' : 'DD/MM/YYYY');
export const shortDateFormat = (): string => (dayjs.locale() === 'en' ? 'MM/DD' : 'DD/MM');
export const dateTimeFormat = (): string => `${dateFormat()} HH:mm`;

export default dayjs;
