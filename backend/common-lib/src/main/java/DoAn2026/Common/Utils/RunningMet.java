package DoAn2026.Common.Utils;

/**
 * MET chạy bộ theo tốc độ (nguồn traincalc.com/met-values, km/h = mph × 1.609344).
 * Giống hệt route-service/app/core/met.py: Route đổi mục tiêu calo sang km, Running tính calo đã đốt,
 * hai bên phải ra cùng một số. Nội suy tuyến tính, ngoài bảng lấy giá trị biên.
 */
public final class RunningMet {
    private RunningMet() {}

    public static final double MPH_TO_KMH = 1.609344;
    private static final double[] MPH = {4.0, 5.0, 6.0, 7.0, 8.0, 9.0, 10.0, 11.0};
    private static final double[] MET = {6.5, 8.5, 9.3, 11.0, 12.0, 13.0, 14.8, 16.8};
    // Không làm tròn mốc tốc độ: met(8) = 8.4419 chỉ đúng với mốc chính xác (6.437376, 8.04672, ...)
    private static final double[] SPEEDS_KMH = new double[MPH.length];

    static {
        for (int i = 0; i < MPH.length; i++) {
            SPEEDS_KMH[i] = MPH[i] * MPH_TO_KMH;
        }
    }

    public static double met(double speedKmh) {
        if (speedKmh <= SPEEDS_KMH[0]) {
            return MET[0];
        }
        int last = SPEEDS_KMH.length - 1;
        if (speedKmh >= SPEEDS_KMH[last]) {
            return MET[last];
        }
        int i = 0;
        while (speedKmh >= SPEEDS_KMH[i + 1]) {
            i++;
        }
        double ratio = (speedKmh - SPEEDS_KMH[i]) / (SPEEDS_KMH[i + 1] - SPEEDS_KMH[i]);
        return MET[i] + (MET[i + 1] - MET[i]) * ratio;
    }

    /**
     * kcal = MET × cân nặng (kg) × giờ.
     */
    public static double kcal(double speedKmh, double weightKg, double seconds) {
        return met(speedKmh) * weightKg * seconds / 3600.0;
    }
}
