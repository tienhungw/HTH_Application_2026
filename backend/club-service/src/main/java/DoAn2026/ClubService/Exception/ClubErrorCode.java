package DoAn2026.ClubService.Exception;

import DoAn2026.Common.Exception.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Mã lỗi riêng của Club Service (dải 5xxx; 5031–5041 sự kiện (6B), 5042–5047 bài đăng, lịch tập, admin (6C)).
 * Message nằm trong i18n/messages_*.properties.
 */
@Getter
public enum ClubErrorCode implements ErrorCode {

    CLUB_NOT_FOUND(5001, HttpStatus.NOT_FOUND, "club.error.club_not_found"),
    CLUB_SUSPENDED(5002, HttpStatus.FORBIDDEN, "club.error.club_suspended"),
    NOT_CLUB_MEMBER(5003, HttpStatus.FORBIDDEN, "club.error.not_club_member"),
    CLUB_PERMISSION_DENIED(5004, HttpStatus.FORBIDDEN, "club.error.club_permission_denied"),
    CLUB_NAME_TAKEN(5005, HttpStatus.CONFLICT, "club.error.club_name_taken"),
    CLUB_REQUEST_NOT_FOUND(5006, HttpStatus.NOT_FOUND, "club.error.club_request_not_found"),
    CLUB_REQUEST_NOT_PENDING(5007, HttpStatus.CONFLICT, "club.error.club_request_not_pending"),
    TOO_MANY_PENDING_REQUESTS(5008, HttpStatus.BAD_REQUEST, "club.error.too_many_pending_requests"),
    LED_CLUB_LIMIT_EXCEEDED(5009, HttpStatus.BAD_REQUEST, "club.error.led_club_limit_exceeded"),
    JOINED_CLUB_LIMIT_EXCEEDED(5010, HttpStatus.BAD_REQUEST, "club.error.joined_club_limit_exceeded"),
    CLUB_FULL(5011, HttpStatus.CONFLICT, "club.error.club_full"),
    ALREADY_CLUB_MEMBER(5012, HttpStatus.CONFLICT, "club.error.already_club_member"),
    JOIN_REQUEST_ALREADY_PENDING(5013, HttpStatus.CONFLICT, "club.error.join_request_already_pending"),
    JOIN_REQUEST_NOT_FOUND(5014, HttpStatus.NOT_FOUND, "club.error.join_request_not_found"),
    LEADER_CANNOT_LEAVE(5015, HttpStatus.CONFLICT, "club.error.leader_cannot_leave"),
    MEMBER_NOT_FOUND(5016, HttpStatus.NOT_FOUND, "club.error.member_not_found"),
    INVALID_ROLE_CHANGE(5017, HttpStatus.BAD_REQUEST, "club.error.invalid_role_change"),
    INVITATION_NOT_FOUND(5018, HttpStatus.NOT_FOUND, "club.error.invitation_not_found"),
    INVITATION_NOT_PENDING(5019, HttpStatus.CONFLICT, "club.error.invitation_not_pending"),
    INVITATION_ALREADY_PENDING(5020, HttpStatus.CONFLICT, "club.error.invitation_already_pending"),
    INVITEE_NOT_FRIEND(5021, HttpStatus.FORBIDDEN, "club.error.invitee_not_friend"),
    INVITEE_ALREADY_MEMBER(5022, HttpStatus.CONFLICT, "club.error.invitee_already_member"),
    USER_NOT_AVAILABLE(5023, HttpStatus.CONFLICT, "club.error.user_not_available"),
    CANNOT_TARGET_SELF(5024, HttpStatus.BAD_REQUEST, "club.error.cannot_target_self"),
    SOCIAL_SERVICE_UNAVAILABLE(5025, HttpStatus.SERVICE_UNAVAILABLE, "club.error.social_service_unavailable"),
    INVALID_MEDIA(5026, HttpStatus.BAD_REQUEST, "club.error.invalid_media"),
    MEDIA_UPLOAD_UNAVAILABLE(5027, HttpStatus.SERVICE_UNAVAILABLE, "club.error.media_upload_unavailable"),
    INVALID_MEMBER_RANGE(5028, HttpStatus.BAD_REQUEST, "club.error.invalid_member_range"),
    CLUB_LIMIT_REACHED_FOR_INVITATIONS(5029, HttpStatus.BAD_REQUEST, "club.error.club_limit_reached_for_invitations"),
    NOTHING_TO_UPDATE(5030, HttpStatus.BAD_REQUEST, "club.error.nothing_to_update"),

    // ---- Sự kiện (phần 6B) ----
    EVENT_NOT_FOUND(5031, HttpStatus.NOT_FOUND, "club.error.event_not_found"),
    EVENT_NOT_PENDING(5032, HttpStatus.CONFLICT, "club.error.event_not_pending"),
    EVENT_NOT_EDITABLE(5033, HttpStatus.CONFLICT, "club.error.event_not_editable"),
    EVENT_NOT_JOINABLE(5034, HttpStatus.CONFLICT, "club.error.event_not_joinable"),
    EVENT_ALREADY_JOINED(5035, HttpStatus.CONFLICT, "club.error.event_already_joined"),
    EVENT_NOT_JOINED(5036, HttpStatus.NOT_FOUND, "club.error.event_not_joined"),
    EVENT_FULL(5037, HttpStatus.CONFLICT, "club.error.event_full"),
    EVENT_ALREADY_STARTED(5038, HttpStatus.CONFLICT, "club.error.event_already_started"),
    EVENT_NOT_CANCELLABLE(5039, HttpStatus.CONFLICT, "club.error.event_not_cancellable"),
    INVALID_EVENT_WINDOW(5040, HttpStatus.BAD_REQUEST, "club.error.invalid_event_window"),
    INVALID_EVENT_TARGET(5041, HttpStatus.BAD_REQUEST, "club.error.invalid_event_target"),

    // ---- Bài đăng, lịch tập, admin (phần 6C) ----
    POST_NOT_FOUND(5042, HttpStatus.NOT_FOUND, "club.error.post_not_found"),
    PINNED_POST_LIMIT_EXCEEDED(5043, HttpStatus.BAD_REQUEST, "club.error.pinned_post_limit_exceeded"),
    SCHEDULE_NOT_FOUND(5044, HttpStatus.NOT_FOUND, "club.error.schedule_not_found"),
    SCHEDULE_LIMIT_EXCEEDED(5045, HttpStatus.BAD_REQUEST, "club.error.schedule_limit_exceeded"),
    CLUB_ALREADY_SUSPENDED(5046, HttpStatus.CONFLICT, "club.error.club_already_suspended"),
    CLUB_NOT_SUSPENDED(5047, HttpStatus.CONFLICT, "club.error.club_not_suspended"),
    // Buổi chạy không được tính trong sự kiện này
    EVENT_RUN_NOT_FOUND(5048, HttpStatus.NOT_FOUND, "club.error.event_run_not_found"),
    // Running Service không trả lời khi leader xem đường chạy
    RUN_TRACK_UNAVAILABLE(5049, HttpStatus.SERVICE_UNAVAILABLE, "club.error.run_track_unavailable"),
    // Kết thúc sớm chỉ áp dụng cho sự kiện đã đăng và đang diễn ra
    EVENT_NOT_ONGOING(5050, HttpStatus.CONFLICT, "club.error.event_not_ongoing"),
    // Buổi chạy đã chia sẻ lên CLB này rồi
    ACTIVITY_ALREADY_SHARED(5051, HttpStatus.CONFLICT, "club.error.activity_already_shared"),
    ACTIVITY_NOT_FOUND(5052, HttpStatus.NOT_FOUND, "club.error.activity_not_found"),
    // Danh sách cộng tác viên khi tạo CLB không hợp lệ (trùng, chính mình, không phải bạn bè)
    INVALID_COLLABORATORS(5053, HttpStatus.BAD_REQUEST, "club.error.invalid_collaborators"),
    // Không lấy được số liệu buổi chạy từ Running (không phải buổi của mình, chưa kết thúc, hoặc Running lỗi)
    RUN_NOT_SHAREABLE(5054, HttpStatus.BAD_REQUEST, "club.error.run_not_shareable"),
    // Tạm dừng: chỉ sự kiện đã đăng, chưa kết thúc và đang không tạm dừng
    EVENT_NOT_PAUSABLE(5055, HttpStatus.CONFLICT, "club.error.event_not_pausable"),
    // Tiếp tục: sự kiện không ở trạng thái tạm dừng (hoặc đã kết thúc)
    EVENT_NOT_PAUSED(5056, HttpStatus.CONFLICT, "club.error.event_not_paused");

    private final int code;
    private final HttpStatus httpStatus;
    private final String messageKey;

    ClubErrorCode(int code, HttpStatus httpStatus, String messageKey) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.messageKey = messageKey;
    }
}
