package DoAn2026.Common.Utils;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

public final class TransactionUtils {
    private TransactionUtils() {}

    /**
     * Chạy sau khi transaction commit thành công (không có transaction thì chạy ngay). Dùng cho tác vụ
     * ra bên ngoài như gửi event, gửi mail, xóa ảnh: nếu làm trước mà transaction rollback thì không rút lại được.
     */
    public static void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
