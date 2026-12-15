package DoAn2026.Common.Exception;


/**
 * Kafka chỉ giữ thứ tự trong một topic: event cập nhật có thể tới trước auth.user-registered.
 * Ném exception này để Kafka thử lại theo backoff đã cấu hình trong common-lib; hết lượt thử thì vào topic .DLT.
 */
public class UserNotYetCopiedException extends RuntimeException {

    public UserNotYetCopiedException(String userId) {
        super("User " + userId + " has not been copied yet");
    }
}
