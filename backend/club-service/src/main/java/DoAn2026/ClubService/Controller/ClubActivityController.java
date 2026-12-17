package DoAn2026.ClubService.Controller;

import DoAn2026.ClubService.Dto.Activity.ClubActivityDtos.ClubActivityLeaderboardResponse;
import DoAn2026.ClubService.Dto.Activity.ClubActivityDtos.ClubActivityResponse;
import DoAn2026.ClubService.Dto.Activity.ClubActivityDtos.ShareActivityRequest;
import DoAn2026.ClubService.Service.ClubActivityService;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping(ApiConstants.API_BASE + "/clubs/{clubId}/activities")
@RequiredArgsConstructor
@Tag(name = "Club Activity", description = "Buổi chạy thành viên chia sẻ lên CLB và bảng xếp hạng theo tuần / tháng. "
        + "Chỉ buổi được chia sẻ mới hiện; CLB công khai ai cũng xem được, CLB riêng tư chỉ thành viên.")
public class ClubActivityController {

    private final ClubActivityService activityService;
    private final MessageTranslator translator;

    @PostMapping
    @Operation(summary = "Chia sẻ buổi chạy lên CLB (Member)",
            description = "Buổi chạy đã kết thúc của chính mình. Mỗi buổi chia sẻ một lần cho mỗi CLB (5051). "
                    + "Không lấy được số liệu từ Running: 5054.")
    public ResponseEntity<ApiResponse<ClubActivityResponse>> share(@PathVariable @ValidId String clubId,
                                                                   @Valid @RequestBody ShareActivityRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(activityService.share(clubId, request), translator.get("club.activity.shared.success")));
    }

    @GetMapping
    @Operation(summary = "Dòng hoạt động của CLB", description = "Mới chia sẻ nhất trước.")
    public ApiResponse<PageResponse<ClubActivityResponse>> list(
            @PathVariable @ValidId String clubId,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "{validation.min}")
            @Max(value = 30, message = "{validation.max}") int size) {
        return ApiResponse.success(activityService.list(clubId, page, size), translator.get("club.activity.list.success"));
    }

    @DeleteMapping("/{activityId}")
    @Operation(summary = "Gỡ hoạt động", description = "Người chia sẻ, hoặc Leader / Collaborator.")
    public ApiResponse<Void> delete(@PathVariable @ValidId String clubId, @PathVariable Long activityId) {
        activityService.delete(clubId, activityId);
        return ApiResponse.success(null, translator.get("club.activity.deleted.success"));
    }

    @GetMapping("/leaderboard")
    @Operation(summary = "Bảng xếp hạng CLB theo kỳ",
            description = "period = WEEK (Thứ Hai–Chủ Nhật) | MONTH, date (yyyy-MM-dd) thuộc kỳ cần xem, mặc định hôm nay. "
                    + "Tổng km các buổi đã chia sẻ, kèm tổng của cả CLB.")
    public ApiResponse<ClubActivityLeaderboardResponse> leaderboard(
            @PathVariable @ValidId String clubId,
            @RequestParam(defaultValue = "WEEK") @Pattern(regexp = "WEEK|MONTH", message = "{validation.pattern}") String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.success(activityService.leaderboard(clubId, period, date),
                translator.get("club.activity.leaderboard.success"));
    }
}
