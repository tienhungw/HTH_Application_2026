package DoAn2026.ClubService.Service;

import DoAn2026.ClubService.Dto.Request.ClubEventRequest;
import DoAn2026.ClubService.Dto.Response.AdminClubEventResponse;
import DoAn2026.ClubService.Dto.Response.ClubEventResponse;
import DoAn2026.Common.Dto.ReasonRequest;
import DoAn2026.Common.Dto.UploadSignatureResponse;


/**
 * Sự kiện của một CLB: Collaborator tạo (Leader duyệt), Leader tạo thì đăng luôn; thành viên tham gia và xếp hạng.
 */
public interface ClubEventService {

    ClubEventResponse create(String clubId, ClubEventRequest request);

    // Chỉ khi còn chờ duyệt
    ClubEventResponse update(String clubId, String eventId, ClubEventRequest request);

    ClubEventResponse approve(String clubId, String eventId);

    // reason đã kiểm tra (ReasonRules / ReasonRequest)
    ClubEventResponse reject(String clubId, String eventId, String reason);

    ClubEventResponse cancel(String clubId, String eventId, ReasonRequest request);

    // Leader kết thúc sớm sự kiện đang diễn ra: giờ kết thúc = bây giờ, giữ nguyên kết quả
    ClubEventResponse finish(String clubId, String eventId);

    ClubEventResponse pause(String clubId, String eventId);

    ClubEventResponse resume(String clubId, String eventId);

    // Admin hệ thống hủy sự kiện của mọi CLB (cùng logic hủy của Leader), bất kể trạng thái CLB
    AdminClubEventResponse cancelByAdmin(String eventId, String reason);

    ClubEventResponse join(String clubId, String eventId);

    // Chỉ trước khi sự kiện bắt đầu
    void leave(String clubId, String eventId);

    UploadSignatureResponse createCoverSignature(String clubId);
}
