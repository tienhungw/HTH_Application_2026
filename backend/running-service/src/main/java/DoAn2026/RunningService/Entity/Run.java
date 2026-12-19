package DoAn2026.RunningService.Entity;

import DoAn2026.Common.Entity.AuditableEntity;
import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.RunningService.Enums.FinishReason;
import DoAn2026.RunningService.Enums.RouteType;
import DoAn2026.RunningService.Enums.RunAction;
import DoAn2026.RunningService.Enums.RunStatus;
import DoAn2026.RunningService.Enums.TrackSource;
import DoAn2026.RunningService.Exception.RunningErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.locationtech.jts.geom.LineString;
import org.springframework.context.support.DefaultMessageSourceResolvable;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Một buổi chạy. Máy trạng thái RUNNING ⇄ PAUSED → FINISHED, hoặc → DISCARDED (hủy).
 * Thời gian chạy tính bằng đồng hồ server: cộng dồn các khoảng RUNNING, không tính lúc tạm dừng.
 */
@Entity
@Table(name = "runs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Run extends AuditableEntity {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(name = "device_id", nullable = false, length = 36)
    private String deviceId;

    @Column(name = "route_id", nullable = false, length = 36)
    private String routeId;

    @Column(name = "route_request_id", nullable = false, length = 36)
    private String routeRequestId;

    @Enumerated(EnumType.STRING)
    @Column(name = "route_type", nullable = false, length = 10)
    private RouteType routeType;

    @Column(name = "route_distance_m", nullable = false)
    private int routeDistanceM;

    @Column(name = "route_geom", nullable = false, columnDefinition = "geometry(LineString,4326)")
    private LineString routeGeom;

    @Column(name = "route_end_lat", nullable = false)
    private double routeEndLat;

    @Column(name = "route_end_lng", nullable = false)
    private double routeEndLng;

    @Column(name = "weight_kg", nullable = false, precision = 4, scale = 1)
    private BigDecimal weightKg;

    @Column(name = "age")
    private Short age;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private RunStatus status;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "last_resumed_at")
    private LocalDateTime lastResumedAt;

    @Builder.Default
    @Column(name = "active_duration_ms", nullable = false)
    private long activeDurationMs = 0;

    @Builder.Default
    @Column(name = "distance_m", nullable = false)
    private double distanceM = 0;

    @Builder.Default
    @Column(name = "calories", nullable = false)
    private double calories = 0;

    @Builder.Default
    @Column(name = "max_speed_kmh", nullable = false)
    private double maxSpeedKmh = 0;

    @Builder.Default
    @Column(name = "heart_rate_sum", nullable = false)
    private long heartRateSum = 0;

    @Builder.Default
    @Column(name = "heart_rate_samples", nullable = false)
    private int heartRateSamples = 0;

    @Column(name = "max_heart_rate")
    private Short maxHeartRate;

    @Column(name = "last_point_at")
    private LocalDateTime lastPointAt;

    @Column(name = "last_lat")
    private Double lastLat;

    @Column(name = "last_lng")
    private Double lastLng;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "finish_reason", length = 20)
    private FinishReason finishReason;

    @Column(name = "counted")
    private Boolean counted;

    @Column(name = "completion_ratio", precision = 5, scale = 4)
    private BigDecimal completionRatio;

    // Mỗi điểm telemetry xử lý (bộ đệm Redis đủ khi có đúng points_received phần tử; hai bộ đếm sau cho FREQUENT_JUMPS
    // khi chỉ còn điểm mốc). Tăng trong cùng transaction cập nhật quãng đường
    @Builder.Default
    @Column(name = "points_received", nullable = false)
    private int pointsReceived = 0;

    @Builder.Default
    @Column(name = "points_with_gps", nullable = false)
    private int pointsWithGps = 0;

    @Builder.Default
    @Column(name = "points_jump", nullable = false)
    private int pointsJump = 0;

    // Nguồn điểm đã dùng lúc kết thúc; null khi đang chạy
    @Enumerated(EnumType.STRING)
    @Column(name = "track_source", length = 10)
    private TrackSource trackSource;

    // Dựng lúc kết thúc từ nguồn điểm đã chọn (RunRepository.writeTrackGeometry): entity chỉ đọc
    @Column(name = "track_geom", insertable = false, updatable = false, columnDefinition = "geometry(LineString,4326)")
    private LineString trackGeom;

    // Có bệnh tim (mã HEART bên User) thì ngưỡng cảnh báo thấp hơn
    @Builder.Default
    @Column(name = "has_heart_condition", nullable = false)
    private boolean hasHeartCondition = false;

    // Chốt lúc bắt đầu: hồ sơ sức khỏe đổi giữa buổi không làm ngưỡng nhảy
    @Builder.Default
    @Column(name = "hr_alert_threshold", nullable = false)
    private short hrAlertThreshold = 170;

    // Chống gian lận: chỉ gắn cờ, không đổi quãng đường/thành tích. SUSPECTED khi có ít nhất một khoảng nghi ngờ
    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "integrity_status", nullable = false, length = 20)
    private RunIntegrityStatus integrityStatus = RunIntegrityStatus.CLEAN;

    @Builder.Default
    @Column(name = "suspected_distance_m", nullable = false)
    private double suspectedDistanceM = 0;

    @Builder.Default
    @Column(name = "suspected_ratio", nullable = false, precision = 5, scale = 4)
    private BigDecimal suspectedRatio = BigDecimal.ZERO;

    @Column(name = "integrity_reasons", length = 200)
    private String integrityReasons;

    @Column(name = "reviewed_by", length = 36)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_note", length = 500)
    private String reviewNote;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public java.util.List<String> integrityReasonList() {
        if (integrityReasons == null || integrityReasons.isBlank()) {
            return java.util.List.of();
        }
        return java.util.List.of(integrityReasons.split(","));
    }

    public void pause(LocalDateTime now) {
        require(status == RunStatus.RUNNING, RunAction.PAUSE);
        closeRunningInterval(now);
        status = RunStatus.PAUSED;
    }

    public void resume(LocalDateTime now) {
        require(status == RunStatus.PAUSED, RunAction.RESUME);
        lastResumedAt = now;
        status = RunStatus.RUNNING;
    }

    public void finish(FinishReason reason, LocalDateTime now) {
        require(status.isActive(), RunAction.FINISH);
        closeRunningInterval(now);
        status = RunStatus.FINISHED;
        finishedAt = now;
        finishReason = reason;
    }

    public void discard(LocalDateTime now) {
        require(status.isActive(), RunAction.DISCARD);
        closeRunningInterval(now);
        status = RunStatus.DISCARDED;
    }

    public Duration activeDuration(LocalDateTime now) {
        long running = status == RunStatus.RUNNING && lastResumedAt != null
                ? Math.max(0, Duration.between(lastResumedAt, now).toMillis()) : 0;
        return Duration.ofMillis(activeDurationMs + running);
    }

    // Mỗi điểm telemetry xử lý (cùng những điểm trước đây được lưu vào run_track_points)
    public void countPoint(boolean hasGps, boolean jump) {
        pointsReceived++;
        if (hasGps) {
            pointsWithGps++;
        }
        if (jump) {
            pointsJump++;
        }
    }

    public void recordHeartRate(int bpm) {
        heartRateSum += bpm;
        heartRateSamples++;
        if (maxHeartRate == null || bpm > maxHeartRate) {
            maxHeartRate = (short) bpm;
        }
    }

    public Integer averageHeartRate() {
        return heartRateSamples == 0 ? null : (int) Math.round((double) heartRateSum / heartRateSamples);
    }

    // Chốt khoảng RUNNING đang mở; đồng hồ lùi (now < lastResumedAt) thì không trừ
    private void closeRunningInterval(LocalDateTime now) {
        if (status == RunStatus.RUNNING && lastResumedAt != null) {
            activeDurationMs += Math.max(0, Duration.between(lastResumedAt, now).toMillis());
        }
        lastResumedAt = null;
    }

    private void require(boolean allowed, RunAction action) {
        if (!allowed) {
            // Tham số là khóa i18n: GlobalExceptionHandler dịch cả tên thao tác lẫn trạng thái theo ngôn ngữ
            throw new AppException(RunningErrorCode.INVALID_RUN_TRANSITION,
                    new DefaultMessageSourceResolvable(action.messageKey()),
                    new DefaultMessageSourceResolvable("running.status." + status.name().toLowerCase()));
        }
    }
}
