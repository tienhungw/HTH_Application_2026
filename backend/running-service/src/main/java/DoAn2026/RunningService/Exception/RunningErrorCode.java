package DoAn2026.RunningService.Exception;

import DoAn2026.Common.Exception.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Mã lỗi riêng của Running Service (dải 7xxx). Message nằm trong i18n/messages_*.properties.
 */
@Getter
public enum RunningErrorCode implements ErrorCode {

    RUN_NOT_FOUND(7001, HttpStatus.NOT_FOUND, "running.error.run_not_found"),
    NO_ACTIVE_RUN(7002, HttpStatus.NOT_FOUND, "running.error.no_active_run"),
    RUN_ALREADY_ACTIVE(7003, HttpStatus.CONFLICT, "running.error.run_already_active"),
    INVALID_RUN_TRANSITION(7004, HttpStatus.CONFLICT, "running.error.invalid_run_transition"),
    DEVICE_NOT_PAIRED(7005, HttpStatus.CONFLICT, "running.error.device_not_paired"),
    DEVICE_OFFLINE(7006, HttpStatus.CONFLICT, "running.error.device_offline"),
    BODY_METRICS_REQUIRED(7007, HttpStatus.CONFLICT, "running.error.body_metrics_required"),
    ROUTE_NOT_FOUND(7008, HttpStatus.NOT_FOUND, "running.error.route_not_found"),
    DEPENDENCY_UNAVAILABLE(7009, HttpStatus.SERVICE_UNAVAILABLE, "running.error.dependency_unavailable"),

    // ---- Cảnh báo nhịp tim, đánh giá, thống kê (phần 7C) ----
    ALERT_NOT_ACTIVE(7010, HttpStatus.CONFLICT, "running.error.alert_not_active"),
    RUN_NOT_RATEABLE(7011, HttpStatus.CONFLICT, "running.error.run_not_rateable"),
    RATING_LOCKED(7012, HttpStatus.CONFLICT, "running.error.rating_locked"),
    INVALID_PERIOD(7013, HttpStatus.BAD_REQUEST, "running.error.invalid_period"),
    // Thiết bị dùng chung đang được tài khoản khác giữ cho một buổi chạy chưa kết thúc
    DEVICE_IN_USE_BY_ANOTHER_ACCOUNT(7014, HttpStatus.CONFLICT, "running.error.device_in_use_by_another_account"),
    // Chỉ xem xét được buổi chạy đã kết thúc và từng bị gắn cờ
    RUN_NOT_REVIEWABLE(7015, HttpStatus.CONFLICT, "running.error.run_not_reviewable"),
    // Xem buổi chạy / thống kê của người không phải bạn bè
    NOT_FRIEND(7016, HttpStatus.FORBIDDEN, "running.error.not_friend");

    private final int code;
    private final HttpStatus httpStatus;
    private final String messageKey;

    RunningErrorCode(int code, HttpStatus httpStatus, String messageKey) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.messageKey = messageKey;
    }
}
