package DoAn2026.RunningService.Service;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Ghi trạng thái Redis của một buổi chạy NGAY (khi còn giữ khóa dòng runs), không đợi sau commit.
 *
 * <p>Trạng thái được đọc trong transaction có khóa dòng ({@code lockById} / {@code lockActive}). Nếu ghi bằng callback
 * sau commit thì lúc ghi khóa đã nhả: một luồng khác (bản tin cảm biến, job hạn cảnh báo, API) lấy được khóa, đọc trạng
 * thái CŨ còn trong Redis, rồi ghi đè lên trạng thái mới sau commit của nó (lỗi cảnh báo nhịp tim kẹt ALERTING, tạm dừng
 * mất segmentIndex). Ghi trong khóa thì luồng sau luôn đọc được trạng thái mới nhất.
 *
 * <p>Giữ ý định cũ "transaction rollback thì Redis không lệch database": transaction không commit (rollback hoặc không rõ
 * kết quả) thì chạy {@code discard} (xóa key), lần đọc sau dựng lại từ database, nguồn đúng. Ngoài transaction (test,
 * lời gọi trực tiếp) thì chỉ ghi.
 *
 * <p>Chỉ dùng cho trạng thái đọc–sửa–ghi. Lệnh không phụ thuộc trạng thái cũ (xóa key khi kết thúc, sorted set hạn cảnh
 * báo, đẩy WebSocket, Kafka) vẫn chạy sau commit.
 */
public final class LockedRedisWrite {

    private LockedRedisWrite() {}

    public static void write(Runnable write, Runnable discard) {
        write.run();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        discard.run();
                    }
                }
            });
        }
    }
}
