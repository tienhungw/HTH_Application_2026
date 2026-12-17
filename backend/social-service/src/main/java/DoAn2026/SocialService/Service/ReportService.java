package DoAn2026.SocialService.Service;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UploadSignatureResponse;
import DoAn2026.SocialService.Dto.Request.CreateReportRequest;
import DoAn2026.SocialService.Dto.Request.UpdateReportStatusRequest;
import DoAn2026.SocialService.Dto.Response.AdminReportResponse;
import DoAn2026.SocialService.Dto.Response.ReportResponse;
import DoAn2026.SocialService.Dto.Response.ReportStatisticsResponse;
import DoAn2026.SocialService.Enums.ReportStatus;
import DoAn2026.SocialService.Enums.ReportType;


/**
 * Phản hồi, khiếu nại, báo cáo của người dùng hiện tại.
 */
public interface ReportService {

    // Giới hạn app.social.reports-per-day lần mỗi ngày (giờ Việt Nam)
    ReportResponse create(CreateReportRequest request);

    PageResponse<ReportResponse> getMyReports(ReportStatus status, int page, int size);

    ReportResponse getMyReport(Long id);

    UploadSignatureResponse createAttachmentSignature();

    // ---------- Admin xem và xử lý phản hồi/báo cáo ----------


    // Không lọc trạng thái: báo cáo chưa xử lý xong lên trước, chờ lâu nhất trước
    PageResponse<AdminReportResponse> getReports(ReportType type, ReportStatus status, String keyword, int page, int size);

    AdminReportResponse getReport(Long id);

    // Đổi trạng thái rồi thông báo cho người gửi
    AdminReportResponse changeStatus(Long id, UpdateReportStatusRequest request);

    ReportStatisticsResponse getStatistics();
}
