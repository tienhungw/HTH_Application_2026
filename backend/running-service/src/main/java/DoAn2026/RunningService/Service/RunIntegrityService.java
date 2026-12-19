package DoAn2026.RunningService.Service;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.Common.Event.Payload.DevicePayloads.LocationAnomalyPayload;
import DoAn2026.RunningService.Dto.Request.IntegrityReviewRequest;
import DoAn2026.RunningService.Dto.Response.AdminFlaggedRunResponse;
import DoAn2026.RunningService.Dto.Response.RunIntegrityTrackResponse;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunTrackPoint;
import DoAn2026.RunningService.Enums.IntegrityReason;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Chống gian lận buổi chạy. Phát hiện (gắn cờ, không đổi counted) chạy trong lúc chạy và lúc kết thúc; admin xem xét
 * buổi bị gắn cờ: chỉ CONFIRMED_CHEAT mới loại buổi chạy khỏi xếp hạng, tổng quãng đường và thống kê.
 * Luật phát hiện (IntegrityRules) và trạng thái theo buổi chạy (IntegrityState) là lớp package-private trong Service/Impl.
 */
public interface RunIntegrityService {

    // ---------- Admin và API nội bộ ----------

    PageResponse<AdminFlaggedRunResponse> searchFlagged(RunIntegrityStatus status, LocalDateTime from, LocalDateTime to,
                                                        IntegrityReason reason, int page, int size);

    RunIntegrityTrackResponse adminDetail(String runId);

    // club-service xem đường chạy và các khoảng nghi ngờ của buổi chạy trong sự kiện
    RunIntegrityTrackResponse internalTrack(String runId);

    // Phát run.integrity-reviewed (previousStatus -> newStatus) để club/user/social cập nhật
    RunIntegrityTrackResponse review(String runId, IntegrityReviewRequest request);

    // ---------- Phát hiện (gọi từ luồng cảm biến, kết thúc buổi chạy, event của device-service) ----------

    // Mỗi điểm được chấp nhận của buổi đang chạy; true nếu đang có khoảng nghi gian lận (điểm phải lưu làm điểm mốc)
    boolean onAcceptedPoint(Run run, RunTrackPoint point);

    // Lúc kết thúc, trong transaction của RunSessionService.finishBySystem
    void onFinish(Run run, List<RunTrackPoint> points, Duration active);

    // device.location-anomaly (IMPOSSIBLE_TRAVEL) của thiết bị đang dùng cho buổi chạy
    void onLocationAnomaly(Run run, LocationAnomalyPayload anomaly);

    // Phát run.integrity-flagged sau commit nếu buổi chạy SUSPECTED
    void publishFlagged(Run run);
}
