package DoAn2026.Common.Utils;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Cùng giá trị kiểm thử với route-service/tests/test_met_and_goal.py: hai service phải ra cùng một số.
 */
class RunningMetTest {

    @Test
    void met_matchesRouteService() {
        assertThat(RunningMet.met(5)).isCloseTo(6.5, within(1e-4));
        assertThat(RunningMet.met(8)).isCloseTo(8.4419, within(1e-4));
        assertThat(RunningMet.met(10)).isCloseTo(9.6633, within(1e-4));
        assertThat(RunningMet.met(12)).isCloseTo(11.4565, within(1e-4));
        assertThat(RunningMet.met(20)).isCloseTo(16.8, within(1e-4));
    }

    @Test
    void met_tablePointsAndBounds() {
        assertThat(RunningMet.met(6.437376)).isCloseTo(6.5, within(1e-9));
        assertThat(RunningMet.met(17.702784)).isCloseTo(16.8, within(1e-9));
        assertThat(RunningMet.met(0)).isEqualTo(6.5);
    }

    @Test
    void kcal_oneKmAtTenKmhSeventyKg() {
        // 1 km ở 10 km/h = 360 giây
        assertThat(RunningMet.kcal(10, 70, 360)).isCloseTo(9.6633 * 70 * 0.1, within(0.1));
    }

    @Test
    void haversine_knownDistance() {
        // 0.001 độ vĩ ≈ 111.2 m
        assertThat(GeoUtils.haversineMeters(21.0, 105.8, 21.001, 105.8)).isCloseTo(111.2, within(0.2));
        assertThat(GeoUtils.haversineMeters(21.0, 105.8, 21.0, 105.8)).isZero();
    }
}
