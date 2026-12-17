package DoAn2026.SocialService.Enums;

import java.util.List;

/**
 * Loại thông báo kèm tên tham số theo đúng thứ tự {0}, {1}... trong message
 * notification.&lt;TYPE&gt;.title / .body. Database chỉ lưu type + params, tiêu đề và nội dung
 * được dịch lúc trả API theo Accept-Language.
 */
public enum NotificationType {
    FRIEND_REQUEST_RECEIVED("actorName"),
    FRIEND_REQUEST_ACCEPTED("actorName"),
    RUN_INVITATION_RECEIVED("actorName"),
    RUN_INVITATION_ACCEPTED("actorName"),
    RUN_INVITATION_DECLINED("actorName"),
    CLUB_REQUEST_SUBMITTED("actorName", "clubName"),
    CLUB_REQUEST_APPROVED("clubName"),
    CLUB_REQUEST_REJECTED("clubName", "reason"),
    CLUB_MEMBER_INVITED("actorName", "clubName"),
    // actorName thêm sau cùng để không đổi chỉ số {0}, {1} của thông báo đã lưu
    CLUB_EVENT_SUBMITTED("clubName", "eventName", "actorName"),
    CLUB_EVENT_PUBLISHED("clubName", "eventName"),
    HEALTH_ALERT("heartRate", "threshold"),
    FRIEND_SOS("actorName", "time", "mapUrl"),
    FRIEND_SOS_RESOLVED("actorName"),
    REPORT_STATUS_UPDATED("reportTitle", "status"),
    // Admin kết luận buổi chạy bị gắn cờ nghi gian lận (run.integrity-reviewed)
    RUN_INTEGRITY_CLEARED(),
    RUN_INTEGRITY_CONFIRMED("note"),
    // Thông báo của Club Service qua club.notification-requested: tên = "CLUB_" + type bên Club
    CLUB_JOIN_REQUEST_SUBMITTED("actorName", "clubName"),
    CLUB_JOIN_REQUEST_APPROVED("clubName"),
    CLUB_JOIN_REQUEST_REJECTED("clubName"),
    CLUB_ROLE_CHANGED("actorName", "clubName", "role"),
    CLUB_MEMBER_REMOVED("actorName", "clubName"),
    CLUB_LEADERSHIP_TRANSFERRED("clubName", "newLeaderName"),
    CLUB_CLUB_DELETED("clubName", "reason"),
    CLUB_EVENT_APPROVED("clubName", "eventName"),
    CLUB_EVENT_REJECTED("clubName", "eventName", "reason"),
    CLUB_EVENT_CANCELLED("clubName", "eventName", "reason"),
    CLUB_EVENT_PAUSED("clubName", "eventName"),
    CLUB_EVENT_RESUMED("clubName", "eventName"),
    CLUB_NEW_POST("clubName", "postTitle"),
    CLUB_CLUB_SUSPENDED("clubName", "reason"),
    CLUB_CLUB_REACTIVATED("clubName"),
    // Buổi chạy được tính trong sự kiện bị gắn cờ nghi gian lận: báo Leader/Collaborator (reasons đã dịch)
    CLUB_EVENT_RUN_FLAGGED("clubName", "eventName", "runnerName", "reasons"),
    // Leader/Collaborator loại buổi chạy khỏi sự kiện: báo người chạy
    CLUB_EVENT_RUN_DISQUALIFIED("clubName", "eventName", "reason");

    private final List<String> paramNames;

    NotificationType(String... paramNames) {
        this.paramNames = List.of(paramNames);
    }

    public List<String> getParamNames() {
        return paramNames;
    }

    public String titleKey() {
        return "notification." + name() + ".title";
    }

    public String bodyKey() {
        return "notification." + name() + ".body";
    }
}
