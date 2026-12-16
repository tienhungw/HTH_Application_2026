package DoAn2026.UserService.Exception;


/**
 * Kafka chỉ giữ thứ tự trong một topic: event cập nhật (đổi trạng thái, đổi liên hệ, chạy xong)
 * có thể tới trước auth.user-registered. Ném exception này để Kafka thử lại theo backoff
 * đã cấu hình trong common-lib; hết lượt thử thì message vào topic .DLT.
 */
public class ProfileNotYetCreatedException extends RuntimeException {

    public ProfileNotYetCreatedException(String userId) {
        super("User profile " + userId + " has not been created yet");
    }
}
