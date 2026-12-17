package DoAn2026.ClubService.Service;


/**
 * Dọn dữ liệu CLB khi người dùng xóa tài khoản (event auth.user-deleted).
 */
public interface UserDeletionService {

    // Gọi trong transaction của listener: lỗi thì rollback cả lô để Kafka giao lại
    void onUserDeleted(String userId);
}
