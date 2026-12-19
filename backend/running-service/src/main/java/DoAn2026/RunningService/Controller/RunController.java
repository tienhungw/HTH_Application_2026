package DoAn2026.RunningService.Controller;

import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import DoAn2026.RunningService.Dto.Request.RunActionRequest;
import DoAn2026.RunningService.Dto.Request.RunRatingRequest;
import DoAn2026.RunningService.Dto.Request.SosRequest;
import DoAn2026.RunningService.Dto.Request.StartRunRequest;
import DoAn2026.RunningService.Dto.Response.HeartRateAlertResponse;
import DoAn2026.RunningService.Dto.Response.RunRatingResponse;
import DoAn2026.RunningService.Dto.Response.RunSessionResponse;
import DoAn2026.RunningService.Dto.Response.SosResponse;
import DoAn2026.RunningService.Service.RunRatingService;
import DoAn2026.RunningService.Service.RunSafetyService;
import DoAn2026.RunningService.Service.RunSessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Phần ghi của buổi chạy: bắt đầu, lệnh trên buổi đang chạy, an toàn (cảnh báo nhịp tim, SOS), đánh giá.
 * Phần đọc ở RunQueryController. Swagger chia nhóm bằng @Tag ở từng method (springdoc cộng dồn @Tag của lớp và method).
 */
@RestController
@RequestMapping("/api/v1/runs")
@RequiredArgsConstructor
public class RunController {

    static final String TAG_RUN = "Buổi chạy";
    static final String TAG_RUN_DESCRIPTION = "Bắt đầu, tạm dừng, tiếp tục, kết thúc buổi chạy. Vị trí lấy từ thiết bị IoT; "
            + "số liệu realtime đẩy qua WebSocket /ws/running (/user/queue/run-live, /user/queue/run-events)";
    static final String TAG_SAFETY = "An toàn";
    static final String TAG_SAFETY_DESCRIPTION = "Cảnh báo nhịp tim, SOS. Cảnh báo đẩy qua /user/queue/run-events: "
            + "HEART_RATE_ALERT_STARTED, HEART_RATE_ALERT_ENDED, SOS_SENT";
    static final String TAG_RATING = "Đánh giá";
    static final String TAG_RATING_DESCRIPTION = "Đánh giá buổi chạy (phát run.rated cho phần gợi ý tuyến)";

    private final RunSessionService sessionService;
    private final RunSafetyService safetyService;
    private final RunRatingService ratingService;
    private final MessageTranslator translator;

    // ---------- Buổi chạy ----------

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Tag(name = TAG_RUN, description = TAG_RUN_DESCRIPTION)
    @Operation(summary = "Bắt đầu buổi chạy",
            description = "Chạy theo một tuyến đã gợi ý. Cần thiết bị đã ghép và đang ONLINE, đã nhập cân nặng. "
                    + "Lỗi: 7003 đang có buổi chưa kết thúc, 7005 chưa ghép thiết bị, 7006 thiết bị mất kết nối, "
                    + "7007 thiếu cân nặng, 7008 không tìm thấy tuyến, 7009 service khác không phản hồi.")
    public ApiResponse<RunSessionResponse> start(@Valid @RequestBody StartRunRequest request) {
        return ApiResponse.success(sessionService.start(SecurityUtils.getCurrentUserId(), request),
                translator.get("running.start.success"));
    }

    @GetMapping("/current")
    @Tag(name = TAG_RUN, description = TAG_RUN_DESCRIPTION)
    @Operation(summary = "Buổi chạy đang diễn ra",
            description = "Gọi khi mở lại app: tuyến, số liệu hiện tại và toàn bộ đường đã chạy để vẽ lại. "
                    + "Không có buổi nào: 7002.")
    public ApiResponse<RunSessionResponse> current() {
        return ApiResponse.success(sessionService.current(SecurityUtils.getCurrentUserId()),
                translator.get("running.current.success"));
    }

    @PatchMapping("/current")
    @Tag(name = TAG_RUN, description = TAG_RUN_DESCRIPTION)
    @Operation(summary = "Lệnh trên buổi đang chạy",
            description = "action = PAUSE: tạm dừng (thời gian tạm dừng không tính vào thời gian chạy; quãng đường đi "
                    + "trong lúc tạm dừng không được cộng). RESUME: tiếp tục (chỉ khi đang tạm dừng). Hai lệnh này trả "
                    + "RunSessionResponse. FINISH: lưu kết quả và trả tóm tắt để hiện popup; đủ 100 m và 60 giây thì tính "
                    + "vào thành tích (phát run.completed cho CLB và hồ sơ). DISCARD: hủy, không lưu lịch sử, không tính "
                    + "thành tích. Hai lệnh này trả RunSummaryResponse. Không có buổi nào: 7002; sai trạng thái: 7004. "
                    + "Thay POST /current/pause, /current/resume, /current/finish, /current/discard.")
    public ApiResponse<?> act(@Valid @RequestBody RunActionRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        return switch (request.getAction()) {
            case PAUSE -> ApiResponse.success(sessionService.pause(me), translator.get("running.pause.success"));
            case RESUME -> ApiResponse.success(sessionService.resume(me), translator.get("running.resume.success"));
            case FINISH -> ApiResponse.success(sessionService.finish(me), translator.get("running.finish.success"));
            case DISCARD -> ApiResponse.success(sessionService.discard(me), translator.get("running.discard.success"));
        };
    }

    // ---------- An toàn ----------

    @PostMapping("/current/heart-rate-alerts/{alertId}/acknowledge")
    @Tag(name = TAG_SAFETY, description = TAG_SAFETY_DESCRIPTION)
    @Operation(summary = "Tắt cảnh báo nhịp tim",
            description = "Bấm \"Tắt\" trong 10 giây (cộng 3 giây trễ mạng): tạm ngừng cảnh báo 2 phút, bộ đếm lần bỏ "
                    + "lỡ về 0. Cảnh báo đã kết thúc hoặc quá hạn: 7010.")
    public ApiResponse<HeartRateAlertResponse> acknowledge(@PathVariable @ValidId String alertId) {
        return ApiResponse.success(safetyService.acknowledge(SecurityUtils.getCurrentUserId(), alertId),
                translator.get("running.alert.acknowledge.success"));
    }

    @PostMapping("/sos")
    @Tag(name = TAG_SAFETY, description = TAG_SAFETY_DESCRIPTION)
    @Operation(summary = "Gửi SOS",
            description = "Social nhắn SMS kèm link Google Maps cho liên hệ khẩn cấp và báo cho bạn bè. Đang chạy thì "
                    + "dùng vị trí thiết bị; không chạy thì dùng vị trí điện thoại gửi kèm (nếu có). Bấm lại trong 60 "
                    + "giây trả SOS cũ (duplicate = true, HTTP 200), không gửi lần nữa. Báo đã an toàn: "
                    + "POST /api/v1/sos/alerts/{sosId}/resolve (Social).")
    public ResponseEntity<ApiResponse<SosResponse>> sos(@Valid @RequestBody(required = false) SosRequest request) {
        SosResponse response = safetyService.triggerSos(SecurityUtils.getCurrentUserId(),
                request == null ? new SosRequest() : request);
        return ResponseEntity.status(response.isDuplicate() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(ApiResponse.success(response, translator.get(
                        response.isDuplicate() ? "running.sos.duplicate.success" : "running.sos.success")));
    }

    // ---------- Đánh giá ----------

    @PutMapping("/{runId}/rating")
    @Tag(name = TAG_RATING, description = TAG_RATING_DESCRIPTION)
    @Operation(summary = "Đánh giá buổi chạy",
            description = "1–5 sao, tối đa 5 nhãn, nhận xét 500 ký tự. Tạo hoặc sửa trong 24 giờ sau khi kết thúc "
                    + "(quá hạn: 7012). Chỉ buổi đã kết thúc (7011).")
    public ApiResponse<RunRatingResponse> rate(@PathVariable @ValidId String runId, @Valid @RequestBody RunRatingRequest request) {
        return ApiResponse.success(ratingService.rate(SecurityUtils.getCurrentUserId(), runId, request),
                translator.get("running.rating.success"));
    }
}
