#include <unity.h>
#include "BeatTracker.h"

void setUp() {}
void tearDown() {}

void first_beat_only_sets_baseline() {
  BeatTracker tracker;
  TEST_ASSERT_FALSE(tracker.onBeat(750));
  TEST_ASSERT_EQUAL_UINT8(0, tracker.count());
  TEST_ASSERT_FLOAT_WITHIN(0.01f, 0, tracker.average());
}

void first_interval_is_not_divided_by_four() {
  BeatTracker tracker;
  tracker.onBeat(0);
  TEST_ASSERT_TRUE(tracker.onBeat(750));
  TEST_ASSERT_EQUAL_UINT8(1, tracker.count());
  TEST_ASSERT_FLOAT_WITHIN(0.01f, 80, tracker.average());
}

void moving_average_keeps_last_four_intervals() {
  BeatTracker tracker;
  tracker.onBeat(0);
  tracker.onBeat(1000);  // 60
  tracker.onBeat(1750);  // 80
  tracker.onBeat(2350);  // 100
  tracker.onBeat(2850);  // 120
  TEST_ASSERT_FLOAT_WITHIN(0.01f, 90, tracker.average());
  tracker.onBeat(3250);  // 150, replaces 60
  TEST_ASSERT_EQUAL_UINT8(4, tracker.count());
  TEST_ASSERT_FLOAT_WITHIN(0.01f, 112.5f, tracker.average());
}

void reset_discards_previous_session() {
  BeatTracker tracker;
  tracker.onBeat(0);
  tracker.onBeat(500);
  tracker.reset();
  TEST_ASSERT_EQUAL_UINT8(0, tracker.count());
  TEST_ASSERT_FLOAT_WITHIN(0.01f, 0, tracker.latest());
  TEST_ASSERT_FALSE(tracker.onBeat(10000));
  TEST_ASSERT_TRUE(tracker.onBeat(11000));
  TEST_ASSERT_FLOAT_WITHIN(0.01f, 60, tracker.average());
}

void timeout_invalidates_old_bpm() {
  BeatTracker tracker;
  tracker.onBeat(0);
  tracker.onBeat(750);
  tracker.expire(3749);
  TEST_ASSERT_EQUAL_UINT8(1, tracker.count());
  tracker.expire(3750);
  TEST_ASSERT_EQUAL_UINT8(0, tracker.count());
  TEST_ASSERT_FLOAT_WITHIN(0.01f, 0, tracker.average());
  TEST_ASSERT_FALSE(tracker.onBeat(4000));
}

void premature_peak_does_not_move_baseline() {
  BeatTracker tracker;
  tracker.onBeat(0);
  TEST_ASSERT_FALSE(tracker.onBeat(0));
  TEST_ASSERT_FALSE(tracker.onBeat(200));
  TEST_ASSERT_TRUE(tracker.onBeat(750));
  TEST_ASSERT_FLOAT_WITHIN(0.01f, 80, tracker.average());
}

void slow_interval_starts_new_measurement() {
  BeatTracker tracker;
  tracker.onBeat(0);
  tracker.onBeat(750);
  TEST_ASSERT_FALSE(tracker.onBeat(2350));
  TEST_ASSERT_EQUAL_UINT8(0, tracker.count());
  TEST_ASSERT_TRUE(tracker.onBeat(3350));
  TEST_ASSERT_FLOAT_WITHIN(0.01f, 60, tracker.average());
}

void supported_interval_boundaries() {
  BeatTracker tracker;
  tracker.onBeat(0);
  TEST_ASSERT_FALSE(tracker.onBeat(272));
  TEST_ASSERT_TRUE(tracker.onBeat(273));
  TEST_ASSERT_TRUE(tracker.onBeat(1773));  // 1500 ms = 40 BPM
  TEST_ASSERT_FLOAT_WITHIN(0.01f, 40, tracker.latest());

}

void timestamp_wrap_preserves_interval_and_timeout() {
  BeatTracker tracker;
  const uint32_t first = UINT32_MAX - 499;
  tracker.onBeat(first);
  TEST_ASSERT_TRUE(tracker.onBeat(250));  // 750 ms across wrap
  TEST_ASSERT_FLOAT_WITHIN(0.01f, 80, tracker.average());
  tracker.expire(3250);
  TEST_ASSERT_EQUAL_UINT8(0, tracker.count());
}

int main() {
  UNITY_BEGIN();
  RUN_TEST(first_beat_only_sets_baseline);
  RUN_TEST(first_interval_is_not_divided_by_four);
  RUN_TEST(moving_average_keeps_last_four_intervals);
  RUN_TEST(reset_discards_previous_session);
  RUN_TEST(timeout_invalidates_old_bpm);
  RUN_TEST(premature_peak_does_not_move_baseline);
  RUN_TEST(slow_interval_starts_new_measurement);
  RUN_TEST(supported_interval_boundaries);
  RUN_TEST(timestamp_wrap_preserves_interval_and_timeout);
  return UNITY_END();
}
