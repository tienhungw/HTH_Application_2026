package DoAn2026.ClubService.Controller;

import DoAn2026.ClubService.Dto.Request.ClubPostRequest;
import DoAn2026.ClubService.Dto.Request.ClubScheduleRequest;
import DoAn2026.ClubService.Dto.Response.ClubPostResponse;
import DoAn2026.ClubService.Dto.Response.ClubScheduleResponse;
import DoAn2026.ClubService.Service.ClubContentService;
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
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Nội dung của CLB (cùng ClubContentService): bài đăng ở mục Hoạt động và lịch tập hằng tuần.
 * Swagger vẫn chia hai nhóm: @Tag đặt ở từng method (springdoc cộng dồn @Tag của lớp và method).
 */
@RestController
@RequestMapping(ApiConstants.API_BASE + "/clubs/{clubId}")
@RequiredArgsConstructor
public class ClubContentController {

    private static final String POST_TAG = "Club Post";
    private static final String POST_TAG_DESCRIPTION =
            "Mục Hoạt động của câu lạc bộ: thành viên đọc, Collaborator trở lên viết, sửa, xóa, ghim.";
    private static final String SCHEDULE_TAG = "Club Schedule";
    private static final String SCHEDULE_TAG_DESCRIPTION =
            "Lịch tập chung lặp lại hằng tuần của câu lạc bộ (giờ Việt Nam).";

    private final ClubContentService contentService;
    private final MessageTranslator translator;

    // ---------- Bài đăng ----------

    @GetMapping("/posts")
    @Tag(name = POST_TAG, description = POST_TAG_DESCRIPTION)
    @Operation(summary = "Bài đăng của CLB (Member)", description = "Bài ghim trước, rồi mới nhất.")
    public ApiResponse<PageResponse<ClubPostResponse>> listPosts(
            @PathVariable @ValidId String clubId,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(contentService.getPosts(clubId, page, size), translator.get("club.post.list.success"));
    }

    @PostMapping("/posts")
    @Tag(name = POST_TAG, description = POST_TAG_DESCRIPTION)
    @Operation(summary = "Viết bài (Collaborator)",
            description = "Ghim tối đa 3 bài. notifyMembers = true thì mọi thành viên (trừ người viết) nhận thông báo.")
    public ResponseEntity<ApiResponse<ClubPostResponse>> createPost(@PathVariable @ValidId String clubId,
                                                                    @Valid @RequestBody ClubPostRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(contentService.createPost(clubId, request), translator.get("club.post.created.success")));
    }

    @PutMapping("/posts/{postId}")
    @Tag(name = POST_TAG, description = POST_TAG_DESCRIPTION)
    @Operation(summary = "Sửa bài (Collaborator)",
            description = "Ghi đè toàn bộ, bỏ qua notifyMembers. Đổi ảnh thì ảnh cũ bị xóa trên Cloudinary.")
    public ApiResponse<ClubPostResponse> updatePost(@PathVariable @ValidId String clubId, @PathVariable @Positive(message = "{validation.id.positive}") Long postId,
                                                    @Valid @RequestBody ClubPostRequest request) {
        return ApiResponse.success(contentService.updatePost(clubId, postId, request), translator.get("club.post.updated.success"));
    }

    @DeleteMapping("/posts/{postId}")
    @Tag(name = POST_TAG, description = POST_TAG_DESCRIPTION)
    @Operation(summary = "Xóa bài (Collaborator)", description = "Người quản lý gỡ được mọi bài trong CLB.")
    public ApiResponse<Void> deletePost(@PathVariable @ValidId String clubId, @PathVariable @Positive(message = "{validation.id.positive}") Long postId) {
        contentService.deletePost(clubId, postId);
        return ApiResponse.success(null, translator.get("club.post.deleted.success"));
    }

    // ---------- Lịch tập ----------

    @GetMapping("/schedules")
    @Tag(name = SCHEDULE_TAG, description = SCHEDULE_TAG_DESCRIPTION)
    @Operation(summary = "Lịch tập (Member)",
            description = "Sắp theo thứ trong tuần rồi giờ bắt đầu, kèm lần diễn ra kế tiếp. includeInactive chỉ có hiệu lực "
                    + "với Collaborator trở lên.")
    public ApiResponse<List<ClubScheduleResponse>> listSchedules(@PathVariable @ValidId String clubId,
                                                                 @RequestParam(defaultValue = "false") boolean includeInactive) {
        return ApiResponse.success(contentService.getSchedules(clubId, includeInactive),
                translator.get("club.schedule.list.success"));
    }

    @PostMapping("/schedules")
    @Tag(name = SCHEDULE_TAG, description = SCHEDULE_TAG_DESCRIPTION)
    @Operation(summary = "Tạo lịch tập (Collaborator)", description = "Tối đa 20 lịch mỗi CLB. dayOfWeek: 1 = Thứ Hai ... 7 = Chủ Nhật.")
    public ResponseEntity<ApiResponse<ClubScheduleResponse>> createSchedule(@PathVariable @ValidId String clubId,
                                                                            @Valid @RequestBody ClubScheduleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(contentService.createSchedule(clubId, request), translator.get("club.schedule.created.success")));
    }

    @PutMapping("/schedules/{scheduleId}")
    @Tag(name = SCHEDULE_TAG, description = SCHEDULE_TAG_DESCRIPTION)
    @Operation(summary = "Sửa lịch tập (Collaborator)", description = "Ghi đè toàn bộ; active = false để tạm tắt.")
    public ApiResponse<ClubScheduleResponse> updateSchedule(@PathVariable @ValidId String clubId, @PathVariable @Positive(message = "{validation.id.positive}") Long scheduleId,
                                                            @Valid @RequestBody ClubScheduleRequest request) {
        return ApiResponse.success(contentService.updateSchedule(clubId, scheduleId, request),
                translator.get("club.schedule.updated.success"));
    }

    @DeleteMapping("/schedules/{scheduleId}")
    @Tag(name = SCHEDULE_TAG, description = SCHEDULE_TAG_DESCRIPTION)
    @Operation(summary = "Xóa lịch tập (Collaborator)")
    public ApiResponse<Void> deleteSchedule(@PathVariable @ValidId String clubId, @PathVariable @Positive(message = "{validation.id.positive}") Long scheduleId) {
        contentService.deleteSchedule(clubId, scheduleId);
        return ApiResponse.success(null, translator.get("club.schedule.deleted.success"));
    }
}
