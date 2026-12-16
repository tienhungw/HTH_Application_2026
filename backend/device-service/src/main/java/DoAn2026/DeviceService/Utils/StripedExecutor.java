package DoAn2026.DeviceService.Utils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * N executor đơn luồng, chọn theo hash của key. Cùng một key (mã thiết bị) luôn vào cùng một executor
 * nên bản tin của một thiết bị được xử lý tuần tự đúng thứ tự, các thiết bị khác nhau vẫn chạy song song.
 * Hàng đợi có giới hạn: đầy thì từ chối thay vì ăn hết bộ nhớ khi Redis/Kafka chậm.
 */
public class StripedExecutor {

    private final List<ThreadPoolExecutor> stripes;

    public StripedExecutor(String threadNamePrefix, int stripeCount, int queueCapacity) {
        this.stripes = new ArrayList<>(stripeCount);
        for (int i = 0; i < stripeCount; i++) {
            String threadName = threadNamePrefix + i;
            stripes.add(new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
                    new ArrayBlockingQueue<>(queueCapacity),
                    runnable -> {
                        Thread thread = new Thread(runnable, threadName);
                        thread.setDaemon(true);
                        return thread;
                    },
                    new ThreadPoolExecutor.AbortPolicy()));
        }
    }

    public int indexFor(String key) {
        return Math.floorMod(key.hashCode(), stripes.size());
    }

    /**
     * @return false nếu hàng đợi của executor tương ứng đã đầy (bản tin bị bỏ)
     */
    public boolean submit(String key, Runnable task) {
        try {
            stripes.get(indexFor(key)).execute(task);
            return true;
        } catch (RejectedExecutionException e) {
            return false;
        }
    }

    public void shutdown() {
        stripes.forEach(ThreadPoolExecutor::shutdown);
    }
}
