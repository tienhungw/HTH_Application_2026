package DoAn2026.DeviceService.Exception;

import DoAn2026.Common.Exception.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Mã lỗi riêng của Device Service (dải 6xxx). Message nằm trong i18n/messages_*.properties.
 */
@Getter
public enum DeviceErrorCode implements ErrorCode {

    DEVICE_NOT_FOUND(6001, HttpStatus.NOT_FOUND, "device.error.device_not_found"),
    DEVICE_CODE_ALREADY_EXISTS(6002, HttpStatus.CONFLICT, "device.error.device_code_already_exists"),
    DEVICE_PAIRING_FAILED(6003, HttpStatus.BAD_REQUEST, "device.error.device_pairing_failed"),
    DEVICE_ALREADY_PAIRED(6004, HttpStatus.CONFLICT, "device.error.device_already_paired"),
    USER_ALREADY_HAS_DEVICE(6005, HttpStatus.CONFLICT, "device.error.user_already_has_device"),
    NO_DEVICE_PAIRED(6006, HttpStatus.NOT_FOUND, "device.error.no_device_paired"),
    DEVICE_DISABLED(6007, HttpStatus.CONFLICT, "device.error.device_disabled"),
    PAIRING_TOO_MANY_ATTEMPTS(6008, HttpStatus.TOO_MANY_REQUESTS, "device.error.pairing_too_many_attempts"),
    NO_RECENT_TELEMETRY(6009, HttpStatus.NOT_FOUND, "device.error.no_recent_telemetry"),
    DEVICE_NOT_DISABLED(6010, HttpStatus.CONFLICT, "device.error.device_not_disabled"),
    DEVICE_ALREADY_DISABLED(6011, HttpStatus.CONFLICT, "device.error.device_already_disabled"),
    MQTT_PROVISIONING_FAILED(6012, HttpStatus.SERVICE_UNAVAILABLE, "device.error.mqtt_provisioning_failed"),
    NOTHING_TO_RESET(6013, HttpStatus.BAD_REQUEST, "device.error.nothing_to_reset"),
    DEVICE_NOT_PAIRED(6014, HttpStatus.CONFLICT, "device.error.device_not_paired"),
    // Tài khoản thứ (max + 1) ghép vào thiết bị đã đủ tài khoản; chỉ người này nhận lỗi
    DEVICE_PAIRING_LIMIT_REACHED(6015, HttpStatus.CONFLICT, "device.error.device_pairing_limit_reached"),
    // API nội bộ: thiết bị đang được tài khoản khác giữ cho một buổi chạy chưa kết thúc
    DEVICE_IN_USE(6016, HttpStatus.CONFLICT, "device.error.device_in_use"),
    // Admin gỡ ghép của một người không ghép thiết bị này
    PAIRING_NOT_FOUND(6017, HttpStatus.NOT_FOUND, "device.error.pairing_not_found");

    private final int code;
    private final HttpStatus httpStatus;
    private final String messageKey;

    DeviceErrorCode(int code, HttpStatus httpStatus, String messageKey) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.messageKey = messageKey;
    }
}
