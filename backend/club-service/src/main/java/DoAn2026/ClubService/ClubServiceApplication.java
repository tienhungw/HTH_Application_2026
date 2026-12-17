package DoAn2026.ClubService;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableAsync
@EnableScheduling
@SpringBootApplication
public class ClubServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(ClubServiceApplication.class, args);
    }
}
