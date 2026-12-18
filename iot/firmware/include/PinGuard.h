#pragma once

// Khóa mục "Nâng cao" của cổng cấu hình: sai PIN MAX_FAILURES lần liên tiếp thì khóa LOCK_MS.
// Thuần C++11, thời gian truyền vào (millis) để test được, an toàn khi millis() quay vòng 32 bit.

#include <stdint.h>

#include "TextUtil.h"

class PinGuard {
 public:
  static constexpr uint8_t MAX_FAILURES = 5;
  static constexpr uint32_t LOCK_MS = 5UL * 60UL * 1000UL;

  enum Result : uint8_t { Accepted, Rejected, Locked };

  // Hết thời gian khóa thì tự mở và đếm lại từ đầu
  bool locked(uint32_t now) {
    if (locked_ && now - lockedAt_ >= LOCK_MS) {
      locked_ = false;
      failures_ = 0;
    }
    return locked_;
  }

  uint32_t remainingMs(uint32_t now) {
    if (!locked(now)) return 0;
    return LOCK_MS - (now - lockedAt_);
  }

  // PIN rỗng ở cấu hình (expected) nghĩa là chưa đặt: luôn từ chối
  Result attempt(const char *pin, const char *expected, uint32_t now) {
    if (locked(now)) return Locked;
    if (expected && expected[0] && constantTimeEquals(pin, expected)) {
      failures_ = 0;
      return Accepted;
    }
    if (++failures_ >= MAX_FAILURES) {
      locked_ = true;
      lockedAt_ = now;
      return Locked;
    }
    return Rejected;
  }

  uint8_t failures() const { return failures_; }

 private:
  uint8_t failures_ = 0;
  bool locked_ = false;
  uint32_t lockedAt_ = 0;
};
