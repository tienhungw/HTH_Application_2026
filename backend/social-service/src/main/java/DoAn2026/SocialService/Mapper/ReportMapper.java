package DoAn2026.SocialService.Mapper;

import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.SocialService.Dto.Response.AdminReportResponse;
import DoAn2026.SocialService.Dto.Response.ReportResponse;
import DoAn2026.SocialService.Entity.Report;

import java.util.List;
import java.util.Map;

public final class ReportMapper {
    private ReportMapper() {}

    public static ReportResponse toResponse(Report report) {
        return ReportResponse.builder()
                .id(report.getId())
                .type(report.getType())
                .targetId(report.getTargetId())
                .title(report.getTitle())
                .content(report.getContent())
                .attachments(attachmentsOf(report))
                .status(report.getStatus())
                .adminNote(report.getAdminNote())
                .handledAt(report.getHandledAt())
                .createdAt(report.getCreatedAt())
                .build();
    }

    // users: bản tóm tắt người gửi và admin xử lý, lấy cho cả trang bằng một truy vấn
    public static AdminReportResponse toAdmin(Report report, Map<String, UserSummaryResponse> users) {
        return AdminReportResponse.builder()
                .id(report.getId())
                .type(report.getType())
                .targetId(report.getTargetId())
                .title(report.getTitle())
                .content(report.getContent())
                .attachments(attachmentsOf(report))
                .status(report.getStatus())
                .adminNote(report.getAdminNote())
                .handledAt(report.getHandledAt())
                .createdAt(report.getCreatedAt())
                .reporter(users.get(report.getReporterId()))
                .targetSnapshot(report.getTargetSnapshot())
                .handledBy(report.getHandledBy() == null ? null : users.get(report.getHandledBy()))
                .updatedAt(report.getUpdatedAt())
                .build();
    }

    private static List<String> attachmentsOf(Report report) {
        return report.getAttachments() == null ? List.of() : List.copyOf(report.getAttachments());
    }
}
