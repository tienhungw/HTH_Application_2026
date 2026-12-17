package DoAn2026.ClubService.Enums;

/**
 * Quyền trong một CLB. Vai trò nào có quyền nào khai báo ở ClubRole (nguồn sự thật duy nhất); service hỏi theo quyền
 * qua ClubPermissionService.require thay vì so vai trò. Các bất biến cấu trúc (Leader không rời CLB, không đặt
 * LEADER qua đổi vai trò, không nhắm vào chính mình, xóa thành viên phải cao cấp hơn hẳn) không phải quyền, kiểm tra riêng.
 */
public enum ClubPermission {

    // ---------- Member ----------

    /** Xem nội dung bên trong CLB: thành viên, danh sách sự kiện, bài đăng, lịch tập, thống kê CLB. */
    CLUB_VIEW,
    /** Mời bạn bè vào CLB. */
    MEMBER_INVITE,
    /** Tham gia / rời sự kiện, xem buổi chạy của mình trong sự kiện. */
    EVENT_PARTICIPATE,
    /** Chia sẻ buổi chạy lên CLB. */
    ACTIVITY_SHARE,

    // ---------- Collaborator ----------

    /** Xem, duyệt, từ chối yêu cầu tham gia; nhận thông báo khi có yêu cầu mới. */
    JOIN_REQUEST_REVIEW,
    /** Xem lời mời của CLB, thu hồi lời mời do người khác gửi. */
    INVITATION_MANAGE,
    /** Xóa thành viên (kèm điều kiện cao cấp hơn hẳn người bị xóa). */
    MEMBER_REMOVE,
    /** Tạo sự kiện, lấy chữ ký upload ảnh bìa sự kiện. */
    EVENT_CREATE,
    /**
     * Với sự kiện do mình tạo: xem ở mọi trạng thái, sửa khi chờ duyệt, tạm dừng / tiếp tục, hủy. Kiểm tra theo vai trò
     * hiện tại: Collaborator bị hạ xuống Member thì mất quyền với sự kiện mình đã tạo.
     */
    EVENT_MANAGE_OWN,
    /**
     * Viết / sửa / xóa / ghim mọi bài đăng, tạo / sửa / xóa lịch tập, xem lịch tập đã tắt, xóa buổi chạy người khác chia sẻ,
     * chữ ký upload ảnh bài đăng.
     */
    CONTENT_MANAGE,
    /** Xem và xử lý buổi chạy bị gắn cờ trong sự kiện; nhận thông báo khi có buổi chạy bị gắn cờ. */
    RUN_REVIEW,

    // ---------- Leader ----------

    /** Sửa thông tin CLB, chữ ký upload avatar CLB. */
    CLUB_UPDATE,
    /** Xóa CLB. */
    CLUB_DELETE,
    /** Cấp / thu hồi Collaborator. */
    MEMBER_CHANGE_ROLE,
    /** Chuyển vai trò Leader cho thành viên khác. */
    LEADERSHIP_TRANSFER,
    /** Sự kiện tạo ra được đăng ngay, không chờ duyệt. */
    EVENT_PUBLISH_DIRECTLY,
    /** Duyệt / từ chối sự kiện chờ duyệt; nhận thông báo khi có sự kiện được gửi duyệt. */
    EVENT_REVIEW,
    /** Xem sự kiện ở mọi trạng thái; sửa, tạm dừng / tiếp tục, hủy mọi sự kiện. */
    EVENT_MANAGE_ANY,
    /** Kết thúc sớm sự kiện đang diễn ra. */
    EVENT_FINISH
}
