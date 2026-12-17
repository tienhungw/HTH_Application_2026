package DoAn2026.ClubService.Service;

import DoAn2026.ClubService.Dto.Request.ClubPostRequest;
import DoAn2026.ClubService.Dto.Request.ClubScheduleRequest;
import DoAn2026.ClubService.Dto.Response.ClubPostResponse;
import DoAn2026.ClubService.Dto.Response.ClubScheduleResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UploadSignatureResponse;

import java.util.List;

/**
 * Mục "Hoạt động" của CLB: thành viên đọc, Collaborator trở lên viết, sửa, xóa, ghim.
 */
/**
 * Nội dung của CLB: bài đăng và lịch tập định kỳ.
 */
public interface ClubContentService {

    PageResponse<ClubPostResponse> getPosts(String clubId, int page, int size);

    ClubPostResponse createPost(String clubId, ClubPostRequest request);

    ClubPostResponse updatePost(String clubId, Long postId, ClubPostRequest request);

    void deletePost(String clubId, Long postId);

    UploadSignatureResponse createImageSignature(String clubId);

    // ---------- Lịch tập định kỳ ----------
    // includeInactive chỉ có hiệu lực với Collaborator trở lên
    List<ClubScheduleResponse> getSchedules(String clubId, boolean includeInactive);

    ClubScheduleResponse createSchedule(String clubId, ClubScheduleRequest request);

    ClubScheduleResponse updateSchedule(String clubId, Long scheduleId, ClubScheduleRequest request);

    void deleteSchedule(String clubId, Long scheduleId);
}
