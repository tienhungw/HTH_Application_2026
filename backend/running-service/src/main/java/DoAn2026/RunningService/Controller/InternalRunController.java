package DoAn2026.RunningService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import DoAn2026.RunningService.Dto.Response.PaceProfileResponse;
import DoAn2026.RunningService.Dto.Response.RunIntegrityTrackResponse;
import DoAn2026.RunningService.Dto.Response.ShareSummaryResponse;
import DoAn2026.RunningService.Service.RunIntegrityService;
import DoAn2026.RunningService.Service.RunQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


/**
 * Gateway không định tuyến tới /internal/**; InternalTokenFilter của common-lib kiểm tra X-Internal-Token.
 */
@RestController
@RequestMapping(ApiConstants.INTERNAL_BASE + "/runs")
@RequiredArgsConstructor
@Tag(name = "Nội bộ", description = "Chỉ dành cho service khác, cần header X-Internal-Token")
public class InternalRunController {

    private final RunIntegrityService integrityService;
    private final RunQueryService queryService;
    private final MessageTranslator translator;

    @GetMapping("/{runId}/share-summary")
    @Operation(summary = "Tóm tắt để chia sẻ trong chat",
            description = "Cho Social: quãng đường, thời gian, nhịp độ, polyline (Google Encoded Polyline, tối đa "
                    + "5 000 ký tự, rút gọn hình học khi dài). requesterId không phải chủ hoặc buổi chưa kết thúc: 7001.")
    public ApiResponse<ShareSummaryResponse> shareSummary(@PathVariable @ValidId String runId, @RequestParam @ValidId String requesterId) {
        return ApiResponse.success(queryService.shareSummary(runId, requesterId),
                translator.get("running.internal.success"));
    }

    @GetMapping("/users/{userId}/pace-profile")
    @Operation(summary = "Tốc độ trung bình của người dùng",
            description = "Cho Route đổi mục tiêu calo sang km: trung bình theo thời gian chạy của tối đa 10 buổi "
                    + "tính thành tích gần nhất dài từ 1 km. Chưa có thì averageSpeedKmh = null.")
    public ApiResponse<PaceProfileResponse> paceProfile(@PathVariable @ValidId String userId) {
        return ApiResponse.success(queryService.paceProfile(userId), translator.get("running.internal.success"));
    }

    @GetMapping("/{runId}/integrity")
    @Operation(summary = "Đường chạy và các khoảng nghi ngờ",
            description = "club-service gọi cho leader/collaborator xem buổi chạy bị gắn cờ trong sự kiện của CLB, sau khi "
                    + "đã kiểm tra quyền. Không mở dữ liệu buổi chạy cho mọi thành viên.")
    public ApiResponse<RunIntegrityTrackResponse> integrity(@PathVariable @ValidId String runId) {
        return ApiResponse.success(integrityService.internalTrack(runId), translator.get("running.admin.run_detail.success"));
    }
}
