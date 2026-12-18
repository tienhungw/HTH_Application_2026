#pragma once

// Đổi ngày giờ UTC (từ GPS) sang Unix epoch để đặt đồng hồ hệ thống khi chưa có NTP.
// newlib của ESP32 không có timegm(); dùng thuật toán days_from_civil (Howard Hinnant). Thuần C++11.

#include <stdint.h>

// Số ngày từ 1970-01-01 tới y-m-d theo lịch Gregory
inline int64_t daysFromCivil(int64_t y, unsigned m, unsigned d) {
  y -= m <= 2;
  const int64_t era = (y >= 0 ? y : y - 399) / 400;
  const unsigned yoe = static_cast<unsigned>(y - era * 400);
  const unsigned doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
  const unsigned doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
  return era * 146097 + static_cast<int64_t>(doe) - 719468;
}

// Trả -1 nếu giá trị ngoài khoảng hợp lệ
inline int64_t utcToEpoch(unsigned year, unsigned month, unsigned day,
                          unsigned hour, unsigned minute, unsigned second) {
  if (year < 1970 || month < 1 || month > 12 || day < 1 || day > 31 ||
      hour > 23 || minute > 59 || second > 60) {
    return -1;
  }
  return daysFromCivil(year, month, day) * 86400 + hour * 3600 + minute * 60 + second;
}
