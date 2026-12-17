package DoAn2026.ClubService.Service;

import DoAn2026.ClubService.Dto.Request.EventRunReviewRequest;
import DoAn2026.ClubService.Dto.Response.FlaggedEventRunResponse;
import DoAn2026.ClubService.Entity.ClubEvent;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunCompletedPayload;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunIntegrityFlaggedPayload;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunIntegrityReviewedPayload;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * Cộng buổi chạy (event run.completed của Running Service) vào các sự kiện người chạy đang tham gia.
 */
public interface EventProgressService {

    // Gọi trong transaction của listener; event giao lại không cộng lần hai
    void applyRun(RunCompletedPayload run);

    // run.integrity-flagged: gắn cờ các buổi đã tính (vẫn xếp hạng), báo Leader/Collaborator
    void applyIntegrityFlagged(RunIntegrityFlaggedPayload payload);

    // run.integrity-reviewed: cập nhật trạng thái; buổi đổi từ được tính sang bị loại (hoặc ngược lại) thì tính lại tiến độ
    void applyIntegrityReviewed(RunIntegrityReviewedPayload payload);

    // Tính lại tiến độ của một người trong sự kiện từ các buổi còn được tính
    void recompute(ClubEvent event, String userId);

    // ---------- Leader/Collaborator xem xét buổi chạy bị gắn cờ trong sự kiện ----------

    // Buổi chạy đang bị gắn cờ hoặc đã xem xét trong sự kiện
    List<FlaggedEventRunResponse> listFlagged(String clubId, String eventId);

    // ACCEPT: bỏ cờ trong sự kiện; DISQUALIFY: loại khỏi sự kiện, tính lại tiến độ, báo người chạy
    FlaggedEventRunResponse review(String clubId, String eventId, String runId, EventRunReviewRequest request);

    // Đường chạy và khoảng nghi ngờ, lấy từ Running Service
    JsonNode track(String clubId, String eventId, String runId);
}
