package DoAn2026.SocialService.Exception;

import DoAn2026.Common.Exception.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Mã lỗi riêng của Social Service (dải 4xxx). Message nằm trong i18n/messages_*.properties.
 * Hỏi về cuộc trò chuyện/tin nhắn của người khác luôn trả CONVERSATION_NOT_FOUND / MESSAGE_NOT_FOUND
 * (không trả USER_NOT_FOUND) để không lộ thông tin.
 */
@Getter
public enum SocialErrorCode implements ErrorCode {

    USER_NOT_FOUND(4001, HttpStatus.NOT_FOUND, "social.error.user_not_found"),
    CANNOT_TARGET_SELF(4002, HttpStatus.BAD_REQUEST, "social.error.cannot_target_self"),
    ALREADY_FRIENDS(4003, HttpStatus.CONFLICT, "social.error.already_friends"),
    FRIEND_REQUEST_ALREADY_SENT(4004, HttpStatus.CONFLICT, "social.error.friend_request_already_sent"),
    FRIEND_REQUEST_NOT_FOUND(4005, HttpStatus.NOT_FOUND, "social.error.friend_request_not_found"),
    NOT_FRIENDS(4006, HttpStatus.FORBIDDEN, "social.error.not_friends"),
    FRIEND_LIMIT_EXCEEDED(4007, HttpStatus.BAD_REQUEST, "social.error.friend_limit_exceeded"),
    PENDING_REQUEST_LIMIT_EXCEEDED(4008, HttpStatus.BAD_REQUEST, "social.error.pending_request_limit_exceeded"),
    USER_NOT_AVAILABLE(4009, HttpStatus.CONFLICT, "social.error.user_not_available"),
    RUN_INVITATION_NOT_FOUND(4010, HttpStatus.NOT_FOUND, "social.error.run_invitation_not_found"),
    RUN_INVITATION_ALREADY_PENDING(4011, HttpStatus.CONFLICT, "social.error.run_invitation_already_pending"),
    RUN_INVITATION_NOT_PENDING(4012, HttpStatus.CONFLICT, "social.error.run_invitation_not_pending"),
    INVALID_SCHEDULE_TIME(4013, HttpStatus.BAD_REQUEST, "social.error.invalid_schedule_time"),
    CONVERSATION_NOT_FOUND(4014, HttpStatus.NOT_FOUND, "social.error.conversation_not_found"),
    MESSAGE_NOT_FOUND(4015, HttpStatus.NOT_FOUND, "social.error.message_not_found"),
    MESSAGE_RECALL_NOT_ALLOWED(4016, HttpStatus.FORBIDDEN, "social.error.message_recall_not_allowed"),
    MESSAGE_RECALL_EXPIRED(4017, HttpStatus.CONFLICT, "social.error.message_recall_expired"),
    MESSAGE_ALREADY_RECALLED(4018, HttpStatus.CONFLICT, "social.error.message_already_recalled"),
    INVALID_MESSAGE_CONTENT(4019, HttpStatus.BAD_REQUEST, "social.error.invalid_message_content"),
    INVALID_MEDIA(4020, HttpStatus.BAD_REQUEST, "social.error.invalid_media"),
    MEDIA_UPLOAD_UNAVAILABLE(4021, HttpStatus.SERVICE_UNAVAILABLE, "social.error.media_upload_unavailable"),
    ROUTE_SHARING_UNAVAILABLE(4022, HttpStatus.SERVICE_UNAVAILABLE, "social.error.route_sharing_unavailable"),
    RUN_NOT_FOUND(4023, HttpStatus.NOT_FOUND, "social.error.run_not_found"),
    NOTIFICATION_NOT_FOUND(4024, HttpStatus.NOT_FOUND, "social.error.notification_not_found"),
    PUSH_TOKEN_INVALID(4025, HttpStatus.BAD_REQUEST, "social.error.push_token_invalid"),
    SOS_ALERT_NOT_FOUND(4026, HttpStatus.NOT_FOUND, "social.error.sos_alert_not_found"),
    SOS_ALERT_ALREADY_RESOLVED(4027, HttpStatus.CONFLICT, "social.error.sos_alert_already_resolved"),
    ARTICLE_NOT_FOUND(4028, HttpStatus.NOT_FOUND, "social.error.article_not_found"),
    ARTICLE_NOT_PUBLISHED(4029, HttpStatus.CONFLICT, "social.error.article_not_published"),
    ARTICLE_ALREADY_IN_STATUS(4030, HttpStatus.CONFLICT, "social.error.article_already_in_status"),
    REPORT_NOT_FOUND(4031, HttpStatus.NOT_FOUND, "social.error.report_not_found"),
    REPORT_TARGET_INVALID(4032, HttpStatus.BAD_REQUEST, "social.error.report_target_invalid"),
    REPORT_LIMIT_EXCEEDED(4033, HttpStatus.TOO_MANY_REQUESTS, "social.error.report_limit_exceeded"),
    INVALID_REPORT_STATUS_TRANSITION(4034, HttpStatus.CONFLICT, "social.error.invalid_report_status_transition");

    private final int code;
    private final HttpStatus httpStatus;
    private final String messageKey;

    SocialErrorCode(int code, HttpStatus httpStatus, String messageKey) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.messageKey = messageKey;
    }
}
