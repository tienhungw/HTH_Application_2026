package DoAn2026.RunningService.Service.Impl;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Dựng đúng trình tự gây lỗi "ghi Redis sau khi nhả khóa", không dùng sleep:
 * <ol>
 *   <li>Luồng FIRST khóa dòng runs, đổi trạng thái, commit (khóa nhả). Callback "sau commit" đầu tiên của nó (đăng ký
 *       ngay đầu transaction, tức là trước mọi callback ghi Redis của mã cũ) dừng lại chờ SECOND đọc xong.</li>
 *   <li>SECOND (bắt đầu sau khi FIRST đã giữ khóa) lấy được khóa khi FIRST commit, đọc trạng thái Redis, báo đã đọc.</li>
 *   <li>Lệnh ghi Redis của SECOND chờ tới khi FIRST đã ghi xong: với mã cũ FIRST ghi sau commit nên SECOND ghi đè
 *       trạng thái cũ lên; với mã đã sửa FIRST ghi trước commit (còn giữ khóa) nên SECOND đọc được trạng thái mới.</li>
 * </ol>
 * Các lần chờ có hạn 10 giây chỉ để test không treo khi mã sai, không dùng để canh giờ.
 */
final class TwoThreadRace {

    private static final long TIMEOUT_SECONDS = 10;

    private volatile Thread first;
    private volatile Thread second;
    private final CountDownLatch firstLocked = new CountDownLatch(1);
    private final CountDownLatch secondLoaded = new CountDownLatch(1);
    private final CountDownLatch firstSaved = new CountDownLatch(1);

    boolean isFirst() {
        return Thread.currentThread() == first;
    }

    boolean isSecond() {
        return Thread.currentThread() == second;
    }

    // Gọi ngay sau khi lấy được khóa dòng runs
    void afterLock() {
        if (isFirst()) {
            firstLocked.countDown();
        }
    }

    // Gọi ở đầu transaction (trước khi mã nghiệp vụ đăng ký callback sau commit)
    void atTransactionStart() {
        if (isFirst() && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    await(secondLoaded, "SECOND đọc trạng thái");
                }
            });
        }
    }

    // Gọi sau khi đọc trạng thái Redis
    void afterLoad() {
        if (isSecond()) {
            secondLoaded.countDown();
        }
    }

    // Gọi trước khi ghi trạng thái Redis
    void beforeSave() {
        if (isSecond()) {
            await(firstSaved, "FIRST ghi trạng thái");
        }
    }

    // Gọi sau khi ghi trạng thái Redis
    void afterSave() {
        if (isFirst()) {
            firstSaved.countDown();
        }
    }

    void run(Runnable firstBody, Runnable secondBody) throws InterruptedException {
        AtomicReference<Throwable> error = new AtomicReference<>();
        first = new Thread(() -> guard(firstBody, error), "FIRST");
        second = new Thread(() -> guard(secondBody, error), "SECOND");
        first.start();
        await(firstLocked, "FIRST giữ khóa");
        second.start();
        first.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS * 3));
        second.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS * 3));
        if (error.get() != null) {
            throw new AssertionError("Luồng lỗi: " + error.get(), error.get());
        }
        if (first.isAlive() || second.isAlive()) {
            throw new AssertionError("Luồng chưa xong (treo)");
        }
    }

    private static void guard(Runnable body, AtomicReference<Throwable> error) {
        try {
            body.run();
        } catch (Throwable t) {
            error.compareAndSet(null, t);
        }
    }

    private static void await(CountDownLatch latch, String what) {
        try {
            if (!latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new AssertionError("Hết thời gian chờ: " + what);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }
}
