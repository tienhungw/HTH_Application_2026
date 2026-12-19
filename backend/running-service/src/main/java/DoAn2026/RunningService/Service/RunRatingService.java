package DoAn2026.RunningService.Service;

import DoAn2026.RunningService.Dto.Request.RunRatingRequest;
import DoAn2026.RunningService.Dto.Response.RunRatingResponse;


/**
 * Đánh giá buổi chạy của chính mình (tạo hoặc sửa trong 24 giờ sau khi kết thúc). Mỗi lần lưu phát run.rated
 * để Route dùng làm nhãn huấn luyện xếp hạng (7D).
 */
public interface RunRatingService {

    RunRatingResponse rate(String userId, String runId, RunRatingRequest request);
}
