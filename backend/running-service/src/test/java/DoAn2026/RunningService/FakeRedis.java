package DoAn2026.RunningService;

import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.ZSetOperations;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Redis trong bộ nhớ cho test nhiều luồng: một StringRedisTemplate (mock) có hash, list, sorted set, chuỗi. Mỗi lệnh
 * nguyên tử (khóa trên đối tượng này, như Redis chạy một luồng); MULTI ... EXEC qua execute(SessionCallback) nguyên tử
 * cả khối. Ghi lại thứ tự lệnh ghi ({@link #commands()}) để test xem ai ghi sau cùng. Không có TTL (chỉ ghi lệnh).
 */
@SuppressWarnings({"unchecked", "rawtypes"})
public final class FakeRedis {

    private final Map<String, Map<String, String>> hashes = new HashMap<>();
    private final Map<String, List<String>> lists = new HashMap<>();
    private final Map<String, Map<String, Double>> zsets = new HashMap<>();
    private final Map<String, String> values = new HashMap<>();
    private final List<String> commands = new ArrayList<>();
    private final StringRedisTemplate template = mock(StringRedisTemplate.class);

    public FakeRedis() {
        HashOperations<String, Object, Object> hash = mock(HashOperations.class);
        ListOperations<String, String> list = mock(ListOperations.class);
        ZSetOperations<String, String> zset = mock(ZSetOperations.class);
        ValueOperations<String, String> value = mock(ValueOperations.class);
        when(template.opsForHash()).thenReturn(hash);
        when(template.opsForList()).thenReturn(list);
        when(template.opsForZSet()).thenReturn(zset);
        when(template.opsForValue()).thenReturn(value);

        when(hash.entries(anyString())).thenAnswer(inv -> sync(() -> new LinkedHashMap<Object, Object>(
                hashes.getOrDefault((String) inv.getArgument(0), Map.of()))));
        when(hash.delete(anyString(), any(Object[].class))).thenAnswer(inv -> sync(() -> {
            String key = inv.getArgument(0);
            List<Object> fields = rest(inv.getArguments());
            log("HDEL " + key + " " + fields);
            Map<String, String> h = hashes.get(key);
            long removed = 0;
            if (h != null) {
                for (Object f : fields) {
                    removed += h.remove(f.toString()) != null ? 1 : 0;
                }
                dropIfEmpty(key);
            }
            return removed;
        }));
        doAnswer(inv -> sync(() -> {
            String key = inv.getArgument(0);
            Map<Object, Object> m = inv.getArgument(1);
            log("HSET " + key + " " + new java.util.TreeMap<>(m));
            Map<String, String> h = hashes.computeIfAbsent(key, k -> new HashMap<>());
            m.forEach((k, v) -> h.put(k.toString(), v.toString()));
            return null;
        })).when(hash).putAll(anyString(), anyMap());
        doAnswer(inv -> sync(() -> {
            String key = inv.getArgument(0);
            log("HSET " + key + " " + inv.getArgument(1) + "=" + inv.getArgument(2));
            hashes.computeIfAbsent(key, k -> new HashMap<>()).put(inv.getArgument(1).toString(), inv.getArgument(2).toString());
            return null;
        })).when(hash).put(anyString(), any(), any());

        when(list.range(anyString(), anyLong(), anyLong())).thenAnswer(inv -> sync(() ->
                new ArrayList<>(lists.getOrDefault((String) inv.getArgument(0), List.of()))));
        when(list.rightPushAll(anyString(), anyCollection())).thenAnswer(inv -> sync(() -> {
            String key = inv.getArgument(0);
            Collection<String> items = inv.getArgument(1);
            log("RPUSH " + key + " " + items.size());
            List<String> l = lists.computeIfAbsent(key, k -> new ArrayList<>());
            l.addAll(items);
            return (long) l.size();
        }));
        doAnswer(inv -> sync(() -> {
            String key = inv.getArgument(0);
            List<String> l = lists.get(key);
            if (l != null) {
                int size = l.size();
                long start = (long) inv.getArgument(1) < 0 ? Math.max(0, size + (long) inv.getArgument(1)) : inv.getArgument(1);
                long end = (long) inv.getArgument(2) < 0 ? size + (long) inv.getArgument(2) : Math.min(size - 1, inv.getArgument(2));
                List<String> kept = start > end ? List.of() : new ArrayList<>(l.subList((int) start, (int) end + 1));
                lists.put(key, new ArrayList<>(kept));
            }
            return null;
        })).when(list).trim(anyString(), anyLong(), anyLong());

        when(zset.add(anyString(), anyString(), anyDouble())).thenAnswer(inv -> sync(() -> {
            log("ZADD " + inv.getArgument(0) + " " + inv.getArgument(1));
            return zsets.computeIfAbsent(inv.getArgument(0), k -> new HashMap<>())
                    .put(inv.getArgument(1), inv.getArgument(2)) == null;
        }));
        when(zset.remove(anyString(), any(Object[].class))).thenAnswer(inv -> sync(() -> {
            String key = inv.getArgument(0);
            List<Object> members = rest(inv.getArguments());
            log("ZREM " + key + " " + members);
            Map<String, Double> z = zsets.get(key);
            long removed = 0;
            if (z != null) {
                for (Object m : members) {
                    removed += z.remove(m.toString()) != null ? 1 : 0;
                }
            }
            return removed;
        }));
        when(zset.rangeByScore(anyString(), anyDouble(), anyDouble())).thenAnswer(inv -> sync(() -> {
            Set<String> result = new LinkedHashSet<>();
            zsets.getOrDefault((String) inv.getArgument(0), Map.of()).forEach((m, s) -> {
                if (s >= (double) inv.getArgument(1) && s <= (double) inv.getArgument(2)) {
                    result.add(m);
                }
            });
            return result;
        }));

        when(value.get(anyString())).thenAnswer(inv -> sync(() -> values.get((String) inv.getArgument(0))));
        doAnswer(inv -> sync(() -> {
            log("SET " + inv.getArgument(0));
            values.put(inv.getArgument(0), inv.getArgument(1));
            return null;
        })).when(value).set(anyString(), anyString(), any(Duration.class));
        when(value.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenAnswer(inv -> sync(() -> {
            log("SET NX " + inv.getArgument(0));
            return values.putIfAbsent(inv.getArgument(0), inv.getArgument(1)) == null;
        }));

        when(template.delete(anyString())).thenAnswer(inv -> sync(() -> delete(inv.getArgument(0))));
        when(template.delete(anyCollection())).thenAnswer(inv -> sync(() -> {
            long n = 0;
            for (Object key : (Collection<?>) inv.getArgument(0)) {
                n += delete(key.toString()) ? 1 : 0;
            }
            return n;
        }));
        when(template.hasKey(anyString())).thenAnswer(inv -> sync(() -> exists(inv.getArgument(0))));
        when(template.expire(anyString(), any(Duration.class))).thenAnswer(inv -> sync(() -> {
            log("PEXPIRE " + inv.getArgument(0));
            return exists(inv.getArgument(0));
        }));
        // MULTI ... EXEC: cả khối chạy trong một lần khóa nên luồng khác không thấy trạng thái nửa chừng
        when(template.execute(any(SessionCallback.class))).thenAnswer(inv -> sync(() ->
                ((SessionCallback) inv.getArgument(0)).execute(template)));
        doAnswer(inv -> sync(() -> {
            log("MULTI");
            return null;
        })).when(template).multi();
        when(template.exec()).thenAnswer(inv -> sync(() -> {
            log("EXEC");
            return List.of();
        }));
    }

    public StringRedisTemplate template() {
        return template;
    }

    public synchronized Map<String, String> hash(String key) {
        return new HashMap<>(hashes.getOrDefault(key, Map.of()));
    }

    public synchronized List<String> list(String key) {
        return new ArrayList<>(lists.getOrDefault(key, List.of()));
    }

    public synchronized Set<String> zsetMembers(String key) {
        return new LinkedHashSet<>(zsets.getOrDefault(key, Map.of()).keySet());
    }

    public synchronized String value(String key) {
        return values.get(key);
    }

    public synchronized boolean exists(String key) {
        return hashes.containsKey(key) || lists.containsKey(key) || zsets.containsKey(key) || values.containsKey(key);
    }

    public synchronized List<String> commands() {
        return new ArrayList<>(commands);
    }

    private interface Body<T> {
        T run() throws Throwable;
    }

    private synchronized <T> T sync(Body<T> body) throws Throwable {
        return body.run();
    }

    private void log(String command) {
        commands.add(Thread.currentThread().getName() + ": " + command);
    }

    private boolean delete(String key) {
        log("DEL " + key);
        boolean existed = exists(key);
        hashes.remove(key);
        lists.remove(key);
        zsets.remove(key);
        values.remove(key);
        return existed;
    }

    private void dropIfEmpty(String key) {
        Map<String, String> h = hashes.get(key);
        if (h != null && h.isEmpty()) {
            hashes.remove(key);
        }
    }

    // Tham số varargs sau key: Mockito có thể trả dạng đã trải hoặc một mảng
    private static List<Object> rest(Object[] args) {
        List<Object> out = new ArrayList<>();
        for (int i = 1; i < args.length; i++) {
            if (args[i] instanceof Object[] array) {
                out.addAll(Arrays.asList(array));
            } else if (args[i] != null) {
                out.add(args[i]);
            }
        }
        return out;
    }
}
