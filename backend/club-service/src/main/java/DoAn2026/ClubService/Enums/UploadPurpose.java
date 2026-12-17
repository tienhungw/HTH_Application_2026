package DoAn2026.ClubService.Enums;

/**
 * Mục đích xin chữ ký upload (POST /clubs/uploads/signature). Quyền và thư mục của từng mục đích giữ như các API cũ.
 */
public enum UploadPurpose {
    // Ảnh đại diện cho yêu cầu tạo CLB: thư mục riêng của người gửi, không cần clubId
    CLUB_REQUEST_AVATAR,
    // Ảnh đại diện CLB: Leader, cần clubId
    CLUB_AVATAR,
    // Ảnh bìa sự kiện: Collaborator, cần clubId
    EVENT_COVER,
    // Ảnh bài đăng: Collaborator, cần clubId
    POST_IMAGE
}
