package DoAn2026.RunningService;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * PostgreSQL thật (binary nhúng, không cần Docker) chỉ để có khóa dòng thật: bảng {@code runs(id)} tối giản, khóa bằng
 * {@code SELECT ... FOR UPDATE} trong transaction của {@link DataSourceTransactionManager}. Khóa nhả lúc commit/rollback,
 * rồi Spring mới chạy các callback "sau commit": đúng thứ tự như running-service chạy thật. Schema thật của running_db cần
 * PostGIS (binary nhúng không có) nên entity và các repository khác vẫn ở bộ nhớ trong từng test.
 */
public final class LockingDatabase implements AutoCloseable {

    private final EmbeddedPostgres postgres;
    private final JdbcTemplate jdbc;
    private final DataSourceTransactionManager transactionManager;

    public LockingDatabase() {
        try {
            postgres = EmbeddedPostgres.start();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        // Một DataSource dùng chung: getPostgresDatabase() tạo đối tượng mới mỗi lần gọi, hai đối tượng khác nhau thì
        // JdbcTemplate chạy ngoài transaction và khóa FOR UPDATE nhả ngay
        DataSource dataSource = postgres.getPostgresDatabase();
        jdbc = new JdbcTemplate(dataSource);
        transactionManager = new DataSourceTransactionManager(dataSource);
        jdbc.execute("CREATE TABLE runs (id VARCHAR(36) PRIMARY KEY)");
    }

    public void insertRun(String runId) {
        jdbc.update("INSERT INTO runs (id) VALUES (?)", runId);
    }

    /**
     * Như RunRepository.lockById / lockActive: chờ tới khi transaction đang giữ dòng commit hoặc rollback.
     * Phải gọi trong transaction của {@link #transactionManager()}.
     */
    public void lock(String runId) {
        jdbc.queryForObject("SELECT id FROM runs WHERE id = ? FOR UPDATE", String.class, runId);
    }

    public PlatformTransactionManager transactionManager() {
        return transactionManager;
    }

    public TransactionTemplate requiresNew() {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return template;
    }

    @Override
    public void close() throws IOException {
        postgres.close();
    }
}
