package DoAn2026.DeviceService.Exception;

import DoAn2026.Common.Exception.AppException;

import java.util.Map;

/**
 * Lỗi riêng cho DEVICE_PAIRING_LIMIT_REACHED: pairDevice dùng noRollbackFor với class này để dòng lịch sử
 * PAIRING_REJECTED_LIMIT vẫn được lưu (ghi trong cùng transaction đang khóa dòng thiết bị; mở transaction mới
 * để ghi sẽ chờ khóa của chính transaction ngoài).
 */
public class PairingLimitReachedException extends AppException {

    public PairingLimitReachedException(int maxPairings) {
        super(DeviceErrorCode.DEVICE_PAIRING_LIMIT_REACHED, new Object[]{maxPairings},
                Map.of("maxPairings", maxPairings));
    }
}
