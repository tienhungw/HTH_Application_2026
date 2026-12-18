#pragma once

#include <stdint.h>

// Times come from the sample clock, not the time a FIFO batch is read.
class BeatTracker {
 public:
  static constexpr uint32_t TIMEOUT_MS = 3000;

  // Kết quả của lần gọi onBeat() gần nhất, chỉ dùng cho lệnh Serial "diag"; không ảnh hưởng thuật toán
  enum Outcome : uint8_t { NONE, ACCEPTED, BASELINE, TOO_EARLY, TOO_SLOW };

  void reset() {
    for (float &rate : rates_) rate = 0;
    count_ = next_ = 0;
    lastBeat_ = lastValidBeat_ = 0;
    hasBeat_ = false;
    latest_ = 0;
  }

  void expire(uint32_t now) {
    if (hasBeat_ && now - (count_ ? lastValidBeat_ : lastBeat_) >= TIMEOUT_MS) reset();
  }

  bool onBeat(uint32_t now) {
    expire(now);
    if (!hasBeat_) {
      lastBeat_ = now;
      hasBeat_ = true;
      outcome_ = BASELINE;
      return false;
    }
    const uint32_t interval = now - lastBeat_;
    // Ignore a premature peak without moving the last credible beat.
    if (interval < MIN_INTERVAL_MS) {
      outcome_ = TOO_EARLY;
      return false;
    }
    if (interval > MAX_INTERVAL_MS) {  // Below 40 BPM: establish a new baseline.
      reset();
      lastBeat_ = now;
      hasBeat_ = true;
      outcome_ = TOO_SLOW;
      return false;
    }
    outcome_ = ACCEPTED;
    latest_ = 60000.0f / interval;
    lastBeat_ = lastValidBeat_ = now;
    rates_[next_] = latest_;
    next_ = (next_ + 1) % CAPACITY;
    if (count_ < CAPACITY) ++count_;
    return true;
  }

  float average() const {
    if (count_ == 0) return 0;
    float sum = 0;
    for (uint8_t i = 0; i < count_; ++i) sum += rates_[i];
    return sum / count_;
  }
  float latest() const { return latest_; }
  uint8_t count() const { return count_; }
  Outcome lastOutcome() const { return outcome_; }

 private:
  static constexpr uint8_t CAPACITY = 4;
  static constexpr uint32_t MIN_INTERVAL_MS = (60000UL + 219) / 220;
  static constexpr uint32_t MAX_INTERVAL_MS = 60000UL / 40;
  float rates_[CAPACITY] = {};
  uint8_t count_ = 0;
  uint8_t next_ = 0;
  uint32_t lastBeat_ = 0;
  uint32_t lastValidBeat_ = 0;
  bool hasBeat_ = false;
  float latest_ = 0;
  Outcome outcome_ = NONE;
};
