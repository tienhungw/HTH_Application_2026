package DoAn2026.Common.Configuration;

import DoAn2026.Common.Utils.TimeUtils;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;
import java.util.TimeZone;

/**
 * Chạy trước khi tạo context: múi giờ mặc định của JVM và của Hibernate (JDBC) là giờ Việt Nam. Thời gian trong
 * code là LocalDateTime giờ Việt Nam, cột DB vẫn là TIMESTAMPTZ (lưu thời điểm tuyệt đối) nên dữ liệu cũ không cần
 * chuyển đổi; Hibernate đổi qua lại theo múi giờ này.
 */
public class VietnamTimeZoneEnvironment implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        TimeZone.setDefault(TimeZone.getTimeZone(TimeUtils.ZONE));
        environment.getPropertySources().addLast(new MapPropertySource("vietnamTimeZone",
                Map.of("spring.jpa.properties.hibernate.jdbc.time_zone", TimeUtils.ZONE.getId())));
    }
}
