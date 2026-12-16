"""MET chạy bộ theo tốc độ (nguồn traincalc.com/met-values, km/h = mph × 1.609344).

Running Service (Java) dùng đúng bảng và cách nội suy này: nội suy tuyến tính, ngoài bảng thì lấy giá trị biên.
"""
from bisect import bisect_right

MPH_TO_KMH = 1.609344
_MPH = (4.0, 5.0, 6.0, 7.0, 8.0, 9.0, 10.0, 11.0)
_MET = (6.5, 8.5, 9.3, 11.0, 12.0, 13.0, 14.8, 16.8)
# Không làm tròn: met(8) = 8.4419 chỉ đúng với mốc chính xác (6.437376, 8.04672, ...)
SPEEDS_KMH = tuple(m * MPH_TO_KMH for m in _MPH)


def met(speed_kmh: float) -> float:
    if speed_kmh <= SPEEDS_KMH[0]:
        return _MET[0]
    if speed_kmh >= SPEEDS_KMH[-1]:
        return _MET[-1]
    i = bisect_right(SPEEDS_KMH, speed_kmh) - 1
    x0, x1 = SPEEDS_KMH[i], SPEEDS_KMH[i + 1]
    y0, y1 = _MET[i], _MET[i + 1]
    return y0 + (y1 - y0) * (speed_kmh - x0) / (x1 - x0)


def calories_to_distance_km(kcal: float, weight_kg: float, speed_kmh: float) -> float:
    """kcal = MET × cân nặng × giờ, giờ = km / tốc độ  =>  km = tốc độ × kcal / (MET × cân nặng)."""
    return speed_kmh * kcal / (met(speed_kmh) * weight_kg)


def estimated_calories(distance_m: float, weight_kg: float, speed_kmh: float) -> float:
    hours = distance_m / 1000.0 / speed_kmh
    return met(speed_kmh) * weight_kg * hours
