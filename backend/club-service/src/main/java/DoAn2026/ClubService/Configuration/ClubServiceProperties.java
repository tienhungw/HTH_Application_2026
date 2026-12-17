package DoAn2026.ClubService.Configuration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.time.Period;

/**
 * Các nhóm cấu hình của Club trong application.yaml. Đăng ký bean ở ClubConfig.
 */
public final class ClubServiceProperties {
    private ClubServiceProperties() {}

    // Không bắt buộc: thiếu cấu hình thì các API upload trả MEDIA_UPLOAD_UNAVAILABLE, service vẫn chạy
    @Getter
    @Setter
    @NoArgsConstructor
    @ConfigurationProperties(prefix = "app.cloudinary")
    public static class CloudinaryProperties extends DoAn2026.Common.Media.CloudinaryProperties {
        private String clubFolderPrefix = "doan2026/clubs";
        private String clubRequestFolderPrefix = "doan2026/club-requests";
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.social-service")
    public static class SocialServiceClientProperties {
        @NotBlank
        private String baseUrl;
        @NotNull
        private Duration timeout = Duration.ofSeconds(2);
    }

    // Running Service: đường chạy và khoảng nghi ngờ cho leader xem xét buổi bị gắn cờ
    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.running-service")
    public static class RunningServiceClientProperties {
        @NotBlank
        private String baseUrl;
        @NotNull
        private Duration timeout = Duration.ofSeconds(3);
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.club")
    public static class ClubProperties {
        @Min(1)
        private int maxPendingRequestsPerUser = 3;
        @Min(1)
        private int maxLedClubsPerUser = 5;
        @Min(1)
        private int maxJoinedClubsPerUser = 50;
        @Min(2)
        private int maxMembersPerClub = 500;
        @NotNull
        private Period invitationTtl = Period.ofDays(7);
        @Min(1)
        private int maxPendingInvitationsPerClub = 200;
        @Valid
        @NotNull
        private EventProperties event = new EventProperties();
        // Ảnh bìa sự kiện nằm trong {club-folder-prefix}/{clubId}/{event-folder-suffix}
        @NotBlank
        private String eventFolderSuffix = "events";
        @Min(1)
        private int maxPinnedPosts = 3;
        @Min(1)
        private int maxSchedulesPerClub = 20;
        // Ảnh bài đăng nằm trong {club-folder-prefix}/{clubId}/{post-folder-suffix}
        @NotBlank
        private String postFolderSuffix = "posts";
        @Valid
        @NotNull
        private SuggestionProperties suggestion = new SuggestionProperties();
    }

    // Trọng số của gợi ý CLB: điểm = bạn bè × friendWeight + sự kiện gần đây × eventWeight + bài đăng gần đây × postWeight
    @Getter
    @Setter
    @NoArgsConstructor
    public static class SuggestionProperties {
        @Min(0)
        private int friendWeight = 10;
        @Min(0)
        private int eventWeight = 3;
        @Min(0)
        private int postWeight = 1;
        @NotNull
        private Duration activityWindow = Duration.ofDays(30);
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class EventProperties {
        @NotNull
        private Duration minDuration = Duration.ofHours(1);
        @NotNull
        private Duration maxDuration = Duration.ofDays(90);
        @NotNull
        private Duration maxStartAhead = Duration.ofDays(180);
        @Min(1)
        private int minTargetDistanceMeters = 1000;
        @Min(1)
        private int maxTargetDistanceMeters = 100000;
        @Min(2)
        private int maxParticipantsLimit = 1000;
    }
}
