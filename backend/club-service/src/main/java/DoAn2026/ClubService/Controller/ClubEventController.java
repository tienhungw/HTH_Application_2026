package DoAn2026.ClubService.Controller;

import DoAn2026.ClubService.Dto.Request.ApprovalRequest;
import DoAn2026.ClubService.Dto.Request.ClubEventRequest;
import DoAn2026.ClubService.Dto.Request.EventRunReviewRequest;
import DoAn2026.ClubService.Dto.Response.ClubEventResponse;
import DoAn2026.ClubService.Dto.Response.EventRunResponse;
import DoAn2026.ClubService.Dto.Response.FlaggedEventRunResponse;
import DoAn2026.ClubService.Dto.Response.LeaderboardResponse;
import DoAn2026.ClubService.Dto.Response.MyClubEventResponse;
import DoAn2026.ClubService.Enums.ApprovalAction;
import DoAn2026.ClubService.Enums.ClubEventPhase;
import DoAn2026.ClubService.Enums.ClubEventStatus;
import DoAn2026.ClubService.Enums.ClubEventType;
import DoAn2026.ClubService.Service.ClubEventQueryService;
import DoAn2026.ClubService.Service.ClubEventService;
import DoAn2026.ClubService.Service.EventProgressService;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.ReasonRequest;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Utils.ReasonRules;
import DoAn2026.Common.Validator.ValidId;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping(ApiConstants.API_BASE + "/clubs")
@RequiredArgsConstructor
@Tag(name = "Club Event", description = "Sự kiện của câu lạc bộ, sự kiện tôi tham gia và sự kiện nổi bật: chạy nhiều km nhất (DISTANCE_CHALLENGE) hoặc chạy x km "
        + "nhanh nhất (FASTEST_TIME). Collaborator tạo thì chờ Leader duyệt; Leader tạo thì đăng luôn.")
public class ClubEventController {

    private final ClubEventService eventService;
    private final ClubEventQueryService queryService;
    private final EventProgressService progressService;
    private final MessageTranslator translator;

    @PostMapping("/{clubId}/events")
    @Operation(summary = "Tạo sự kiện (Collaborator)",
            description = "Leader tạo: đăng ngay, thành viên nhận thông báo. Collaborator tạo: chờ Leader duyệt. "
                    + "Bắt đầu trong vòng 180 ngày tới, dài 1 giờ - 90 ngày.")
    public ResponseEntity<ApiResponse<ClubEventResponse>> create(@PathVariable @ValidId String clubId,
                                                                 @Valid @RequestBody ClubEventRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(eventService.create(clubId, request), translator.get("club.event.created.success")));
    }

    @GetMapping("/{clubId}/events")
    @Operation(summary = "Danh sách sự kiện (Member)",
            description = "Member thấy sự kiện đã đăng/đã hủy; Collaborator thấy thêm sự kiện mình tạo; Leader thấy tất cả. "
                    + "phase chỉ áp dụng cho sự kiện đã đăng. Đang diễn ra trước, rồi sắp diễn ra, rồi đã kết thúc.")
    public ApiResponse<PageResponse<ClubEventResponse>> list(
            @PathVariable @ValidId String clubId,
            @RequestParam(required = false) ClubEventStatus status,
            @RequestParam(required = false) ClubEventPhase phase,
            @RequestParam(required = false) ClubEventType type,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(queryService.getEvents(clubId, status, phase, type, page, size),
                translator.get("club.event.list.success"));
    }

    @GetMapping("/{clubId}/events/{eventId}")
    @Operation(summary = "Chi tiết sự kiện (Member)")
    public ApiResponse<ClubEventResponse> detail(@PathVariable @ValidId String clubId, @PathVariable @ValidId String eventId) {
        return ApiResponse.success(queryService.getEvent(clubId, eventId), translator.get("club.event.detail.success"));
    }

    @PutMapping("/{clubId}/events/{eventId}")
    @Operation(summary = "Sửa sự kiện (người tạo hoặc Leader)", description = "Chỉ khi còn chờ duyệt. Ghi đè toàn bộ.")
    public ApiResponse<ClubEventResponse> update(@PathVariable @ValidId String clubId, @PathVariable @ValidId String eventId,
                                                 @Valid @RequestBody ClubEventRequest request) {
        return ApiResponse.success(eventService.update(clubId, eventId, request), translator.get("club.event.updated.success"));
    }

    @PatchMapping("/{clubId}/events/{eventId}/approval")
    @Operation(summary = "Duyệt / từ chối sự kiện (Leader)",
            description = "action = APPROVE: đã quá giờ bắt đầu thì sự kiện chuyển EXPIRED và trả EVENT_NOT_PENDING; thành viên "
                    + "nhận thông báo. action = REJECT: bắt buộc lý do 5-500 ký tự, người tạo nhận thông báo. "
                    + "Thay POST .../approve và .../reject; hủy sự kiện vẫn là POST .../cancel.")
    public ApiResponse<ClubEventResponse> review(@PathVariable @ValidId String clubId, @PathVariable @ValidId String eventId,
                                                 @Valid @RequestBody ApprovalRequest request) {
        if (request.getAction() == ApprovalAction.APPROVE) {
            return ApiResponse.success(eventService.approve(clubId, eventId), translator.get("club.event.approved.success"));
        }
        return ApiResponse.success(eventService.reject(clubId, eventId, ReasonRules.require(request.getReason())),
                translator.get("club.event.rejected.success"));
    }

    @PostMapping("/{clubId}/events/{eventId}/cancel")
    @Operation(summary = "Hủy sự kiện",
            description = "Leader: sự kiện chờ duyệt hoặc đã đăng chưa kết thúc. Người tạo (Collaborator): sự kiện của mình chờ duyệt hoặc đã đăng chưa kết thúc. "
                    + "Hủy sự kiện đã đăng thì người tham gia nhận thông báo.")
    public ApiResponse<ClubEventResponse> cancel(@PathVariable @ValidId String clubId, @PathVariable @ValidId String eventId,
                                                 @Valid @RequestBody ReasonRequest request) {
        return ApiResponse.success(eventService.cancel(clubId, eventId, request), translator.get("club.event.cancelled.success"));
    }

    @PostMapping("/{clubId}/events/{eventId}/finish")
    @Operation(summary = "Kết thúc sớm sự kiện (Leader)",
            description = "Chỉ sự kiện đã đăng đang diễn ra: giờ kết thúc dời về bây giờ, bảng xếp hạng giữ nguyên, "
                    + "buổi chạy sau thời điểm này không được tính. Không đang diễn ra: 5050.")
    public ApiResponse<ClubEventResponse> finish(@PathVariable @ValidId String clubId, @PathVariable @ValidId String eventId) {
        return ApiResponse.success(eventService.finish(clubId, eventId), translator.get("club.event.finished.success"));
    }

    @PostMapping("/{clubId}/events/{eventId}/pause")
    @Operation(summary = "Tạm dừng sự kiện (Leader hoặc người tạo)",
            description = "Sự kiện đã đăng chưa kết thúc: trong lúc tạm dừng buổi chạy không được tính, không tham gia mới; "
                    + "giờ kết thúc giữ nguyên. Không tạm dừng được: 5055. Người tham gia nhận thông báo.")
    public ApiResponse<ClubEventResponse> pause(@PathVariable @ValidId String clubId, @PathVariable @ValidId String eventId) {
        return ApiResponse.success(eventService.pause(clubId, eventId), translator.get("club.event.paused.success"));
    }

    @PostMapping("/{clubId}/events/{eventId}/resume")
    @Operation(summary = "Tiếp tục sự kiện đang tạm dừng (Leader hoặc người tạo)",
            description = "Buổi chạy kết thúc từ lúc này được tính lại. Không đang tạm dừng: 5056.")
    public ApiResponse<ClubEventResponse> resume(@PathVariable @ValidId String clubId, @PathVariable @ValidId String eventId) {
        return ApiResponse.success(eventService.resume(clubId, eventId), translator.get("club.event.resumed.success"));
    }

    @PostMapping("/{clubId}/events/{eventId}/join")
    @Operation(summary = "Tham gia sự kiện (Member)",
            description = "Trước khi sự kiện kết thúc. Chỉ buổi chạy bắt đầu sau lúc tham gia và nằm trọn trong thời gian "
                    + "sự kiện mới được tính.")
    public ApiResponse<ClubEventResponse> join(@PathVariable @ValidId String clubId, @PathVariable @ValidId String eventId) {
        return ApiResponse.success(eventService.join(clubId, eventId), translator.get("club.event.joined.success"));
    }

    @DeleteMapping("/{clubId}/events/{eventId}/join")
    @Operation(summary = "Rời sự kiện (Member)", description = "Chỉ trước khi sự kiện bắt đầu.")
    public ApiResponse<Void> leave(@PathVariable @ValidId String clubId, @PathVariable @ValidId String eventId) {
        eventService.leave(clubId, eventId);
        return ApiResponse.success(null, translator.get("club.event.left.success"));
    }

    @GetMapping("/{clubId}/events/{eventId}/leaderboard")
    @Operation(summary = "Bảng xếp hạng (Member)",
            description = "DISTANCE_CHALLENGE: tổng quãng đường giảm dần. FASTEST_TIME: thời gian tốt nhất tăng dần, ước tính "
                    + "theo nhịp trung bình của buổi chạy đủ quãng đường mục tiêu (chưa có thời gian từng km). Cùng thành tích "
                    + "cùng hạng, ai đạt trước đứng trên; chưa có thành tích ở cuối với rank = null. me: dòng của mình.")
    public ApiResponse<LeaderboardResponse> leaderboard(
            @PathVariable @ValidId String clubId, @PathVariable @ValidId String eventId,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(queryService.getLeaderboard(clubId, eventId, page, size),
                translator.get("club.event.leaderboard.success"));
    }

    @GetMapping("/{clubId}/events/{eventId}/leaderboard/me/runs")
    @Operation(summary = "Buổi chạy của tôi đã được tính (Member)", description = "Mới nhất trước.")
    public ApiResponse<List<EventRunResponse>> myRuns(@PathVariable @ValidId String clubId, @PathVariable @ValidId String eventId) {
        return ApiResponse.success(queryService.getMyRuns(clubId, eventId), translator.get("club.event.runs.success"));
    }

    @GetMapping("/{clubId}/events/{eventId}/flagged-runs")
    @Operation(summary = "Buổi chạy bị gắn cờ trong sự kiện (Collaborator)",
            description = "Buổi chạy được tính trong sự kiện đang bị Running gắn cờ nghi gian lận, hoặc đã được xem xét. "
                    + "Mới nhất trước. Buổi bị gắn cờ vẫn được xếp hạng tới khi bị loại.")
    public ApiResponse<List<FlaggedEventRunResponse>> flaggedRuns(@PathVariable @ValidId String clubId, @PathVariable @ValidId String eventId) {
        return ApiResponse.success(progressService.listFlagged(clubId, eventId),
                translator.get("club.event.flagged_runs.success"));
    }

    @PatchMapping("/{clubId}/events/{eventId}/runs/{runId}/review")
    @Operation(summary = "Xem xét buổi chạy bị gắn cờ (Collaborator)",
            description = "ACCEPT: bỏ cờ trong sự kiện này. DISQUALIFY: loại buổi chạy khỏi sự kiện này (không đổi trạng thái "
                    + "toàn hệ thống), tính lại tiến độ, người chạy nhận thông báo kèm lý do (note).")
    public ApiResponse<FlaggedEventRunResponse> reviewRun(@PathVariable @ValidId String clubId, @PathVariable @ValidId String eventId,
                                                          @PathVariable @ValidId String runId,
                                                          @Valid @RequestBody EventRunReviewRequest request) {
        return ApiResponse.success(progressService.review(clubId, eventId, runId, request),
                translator.get("club.event.run_review.success"));
    }

    @GetMapping("/{clubId}/events/{eventId}/runs/{runId}/track")
    @Operation(summary = "Đường chạy và các khoảng nghi ngờ (Collaborator)",
            description = "GeoJSON đường đã chạy và các khoảng nghi ngờ (thời gian, tốc độ, nhịp tim) của buổi chạy được tính "
                    + "trong sự kiện. Chỉ Leader/Collaborator của CLB.")
    public ApiResponse<JsonNode> runTrack(@PathVariable @ValidId String clubId, @PathVariable @ValidId String eventId, @PathVariable @ValidId String runId) {
        return ApiResponse.success(progressService.track(clubId, eventId, runId),
                translator.get("club.event.run_track.success"));
    }

    // ---------- Sự kiện của tôi ở mọi CLB và sự kiện nổi bật (trước đây MyClubEventController) ----------

    @GetMapping("/events/me")
    @Operation(summary = "Sự kiện tôi tham gia", description = "Mọi CLB chưa xóa, kèm thứ hạng và thành tích hiện tại của tôi.")
    public ApiResponse<PageResponse<MyClubEventResponse>> mine(
            @RequestParam(required = false) ClubEventPhase phase,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(queryService.getMyEvents(phase, page, size), translator.get("club.event.list.success"));
    }

    @GetMapping("/events")
    @Operation(summary = "Khám phá sự kiện (trang chủ, Xem tất cả)",
            description = "Sự kiện đã đăng của CLB công khai hoặc CLB tôi tham gia. joined = true / false lọc sự kiện đã / "
                    + "chưa tham gia (bỏ trống = tất cả); phase = UPCOMING | ONGOING | ENDED; from, to (yyyy-MM-dd) lấy sự "
                    + "kiện diễn ra giao với khoảng này; keyword tìm theo tên. Đang diễn ra trước, rồi sắp diễn ra, rồi đã kết thúc.")
    public ApiResponse<PageResponse<ClubEventResponse>> browse(
            @RequestParam(required = false) Boolean joined,
            @RequestParam(required = false) ClubEventPhase phase,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) @Size(max = 100, message = "{validation.size.max}") String keyword,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(queryService.browse(joined, phase, from, to, keyword, page, size),
                translator.get("club.event.list.success"));
    }

    @GetMapping("/events/highlights")
    @Operation(summary = "Sự kiện nổi bật (trang chủ)",
            description = "Sự kiện đang mở của CLB tôi tham gia (đang diễn ra trước, rồi sắp diễn ra gần nhất); không đủ thì "
                    + "bổ sung sự kiện đông người nhất của CLB công khai.")
    public ApiResponse<List<ClubEventResponse>> highlights(
            @RequestParam(defaultValue = "5") @Min(value = 1, message = "{validation.min}")
            @Max(value = 10, message = "{validation.max}") int limit) {
        return ApiResponse.success(queryService.getHighlights(limit), translator.get("club.event.highlights.success"));
    }
}
