package DoAn2026.SocialService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Dto.MonthlyCountResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UploadSignatureResponse;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Exception.CommonErrorCode;
import DoAn2026.Common.Media.CloudinaryClient;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.CloudinaryProperties;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.PushProperties;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.SocialProperties;
import DoAn2026.SocialService.Dto.Request.CreateReportRequest;
import DoAn2026.SocialService.Dto.Request.UpdateReportStatusRequest;
import DoAn2026.SocialService.Dto.Response.AdminReportResponse;
import DoAn2026.SocialService.Dto.Response.ReportResponse;
import DoAn2026.SocialService.Dto.Response.ReportStatisticsResponse;
import DoAn2026.SocialService.Entity.Report;
import DoAn2026.SocialService.Enums.NotificationType;
import DoAn2026.SocialService.Enums.ReportStatus;
import DoAn2026.SocialService.Enums.ReportType;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import DoAn2026.SocialService.Mapper.ReportMapper;
import DoAn2026.SocialService.Repository.ReportRepository.MonthCount;
import DoAn2026.SocialService.Repository.ReportRepository.StatusTypeCount;
import DoAn2026.SocialService.Repository.ReportRepository;
import DoAn2026.SocialService.Repository.ReportSpecifications;
import DoAn2026.SocialService.Service.NotificationService;
import DoAn2026.SocialService.Service.ReportService;
import DoAn2026.SocialService.Service.UserCopyService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Phản hồi / báo cáo: người dùng gửi và xem báo cáo của mình; admin xem, xử lý, thống kê.
 * Gộp ReportServiceImpl và AdminReportServiceImpl. ReportTargetResolver vẫn là lớp phụ trợ riêng.
 */
@Slf4j
@Service
public class ReportServiceImpl implements ReportService {

    static final String REFERENCE_REPORT = "REPORT";
    static final int STATISTIC_MONTHS = 12;
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy-MM");

    private final ReportRepository reportRepository;
    private final ReportTargetResolver targetResolver;
    private final CloudinaryClient cloudinaryClient;
    private final CloudinaryProperties cloudinaryProperties;
    private final SocialProperties socialProperties;
    private final StringRedisTemplate redis;
    private final UserCopyService userCopyService;
    private final NotificationService notificationService;
    private final MessageSource messageSource;
    private final Clock clock;
    // Tên trạng thái nằm trong params của thông báo (lưu một lần): dùng ngôn ngữ chung như push
    private final Locale pushLocale;
    private final TransactionTemplate transaction;

    public ReportServiceImpl(ReportRepository reportRepository,
                             ReportTargetResolver targetResolver,
                             CloudinaryClient cloudinaryClient,
                             CloudinaryProperties cloudinaryProperties,
                             SocialProperties socialProperties,
                             StringRedisTemplate redis,
                             UserCopyService userCopyService,
                             NotificationService notificationService,
                             MessageSource messageSource,
                             PushProperties pushProperties,
                             Clock clock,
                             PlatformTransactionManager transactionManager) {
        this.reportRepository = reportRepository;
        this.targetResolver = targetResolver;
        this.cloudinaryClient = cloudinaryClient;
        this.cloudinaryProperties = cloudinaryProperties;
        this.socialProperties = socialProperties;
        this.redis = redis;
        this.userCopyService = userCopyService;
        this.notificationService = notificationService;
        this.messageSource = messageSource;
        this.clock = clock;
        this.pushLocale = Locale.forLanguageTag(pushProperties.getDefaultLanguage());
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /**
     * Đếm lượt trước (INCR là nguyên tử nên hai request cùng lúc không cùng lọt qua giới hạn), rồi mới kiểm tra
     * và lưu. Bước sau lỗi thì trả lại lượt: lỗi hệ thống hay dữ liệu sai không được trừ hạn mức của người dùng.
     */
    @Override
    public ReportResponse create(CreateReportRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        String counterKey = consumeDailyQuota(me);
        try {
            List<String> attachments = validateAttachments(request.getAttachments(), me);
            Map<String, Object> snapshot = targetResolver.resolve(request.getType(), request.getTargetId(), me);
            Report report = Report.builder()
                    .reporterId(me)
                    .type(request.getType())
                    .targetId(TextUtils.trimToNull(request.getTargetId()))
                    .title(request.getTitle().trim())
                    .content(request.getContent().trim())
                    .attachments(attachments)
                    .targetSnapshot(snapshot)
                    .status(ReportStatus.PENDING)
                    .build();
            Report saved = transaction.execute(status -> reportRepository.save(report));
            return ReportMapper.toResponse(Objects.requireNonNull(saved));
        } catch (RuntimeException e) {
            refundDailyQuota(counterKey);
            throw e;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ReportResponse> getMyReports(ReportStatus status, int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        PageRequest pageable = PageRequest.of(page, size);
        Page<Report> reports = status == null
                ? reportRepository.findByReporterIdOrderByCreatedAtDesc(me, pageable)
                : reportRepository.findByReporterIdAndStatusOrderByCreatedAtDesc(me, status, pageable);
        return PageResponse.from(reports.map(ReportMapper::toResponse));
    }

    // Của người khác cũng trả NOT_FOUND: không lộ id báo cáo có tồn tại hay không
    @Override
    @Transactional(readOnly = true)
    public ReportResponse getMyReport(Long id) {
        String me = SecurityUtils.getCurrentUserId();
        return reportRepository.findById(id)
                .filter(r -> r.getReporterId().equals(me))
                .map(ReportMapper::toResponse)
                .orElseThrow(() -> new AppException(SocialErrorCode.REPORT_NOT_FOUND));
    }

    // Mỗi người một thư mục: ảnh minh chứng chỉ chấp nhận trong thư mục của chính người gửi
    @Override
    public UploadSignatureResponse createAttachmentSignature() {
        return cloudinaryClient.sign(attachmentFolder(SecurityUtils.getCurrentUserId()));
    }

    /**
     * Key theo ngày giờ Việt Nam, hết hạn sau nửa đêm hôm sau 1 giờ (dư để không rơi đúng lúc đổi ngày).
     *
     * @return key đã tăng, để trả lại lượt khi cần
     */
    String consumeDailyQuota(String me) {
        ZonedDateTime now = TimeUtils.now(clock).atZone(ApiConstants.VIETNAM_ZONE);
        LocalDate today = now.toLocalDate();
        String key = RedisKeys.socialReportDailyCount(me, today);
        Long count = redis.opsForValue().increment(key);
        if (count != null && count == 1) {
            ZonedDateTime expireAt = today.plusDays(1).atStartOfDay(ApiConstants.VIETNAM_ZONE).plusHours(1);
            redis.expire(key, Duration.between(now, expireAt));
        }
        int limit = socialProperties.getReportsPerDay();
        if (count != null && count > limit) {
            throw new AppException(SocialErrorCode.REPORT_LIMIT_EXCEEDED, limit);
        }
        return key;
    }

    // ---------- Admin xem và xử lý (trước đây AdminReportService) ----------

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminReportResponse> getReports(ReportType type, ReportStatus status, String keyword,
                                                        int page, int size) {
        Specification<Report> spec = Specification.where(ReportSpecifications.type(type))
                .and(ReportSpecifications.status(status))
                .and(ReportSpecifications.titleKeyword(keyword));
        PageRequest pageable;
        if (status == null) {
            // Thứ tự đặt trong Specification (CASE theo trạng thái), Pageable không sort
            spec = spec.and(ReportSpecifications.openFirstOldestFirst());
            pageable = PageRequest.of(page, size);
        } else {
            pageable = PageRequest.of(page, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id")));
        }
        Page<Report> reports = reportRepository.findAll(spec, pageable);
        Map<String, UserSummaryResponse> users = usersOf(reports.getContent());
        return PageResponse.from(reports.map(r -> ReportMapper.toAdmin(r, users)));
    }

    @Override
    @Transactional(readOnly = true)
    public AdminReportResponse getReport(Long id) {
        Report report = load(id);
        return ReportMapper.toAdmin(report, usersOf(List.of(report)));
    }

    /**
     * Hai admin xử lý cùng một báo cáo: @Version chặn người lưu sau (CONFLICT). Thông báo tạo trong cùng
     * transaction nên xung đột thì người gửi cũng không nhận thông báo sai.
     */
    @Override
    public AdminReportResponse changeStatus(Long id, UpdateReportStatusRequest request) {
        String adminId = SecurityUtils.getCurrentUserId();
        LocalDateTime now = TimeUtils.now(clock);
        Report report;
        try {
            report = transaction.execute(status -> {
                Report loaded = load(id);
                loaded.changeStatus(request.getStatus(), TextUtils.trimToNull(request.getAdminNote()), adminId, now);
                Map<String, String> params = new HashMap<>();
                params.put("reportTitle", loaded.getTitle());
                params.put("status", statusLabel(request.getStatus()));
                notificationService.notify(List.of(loaded.getReporterId()), NotificationType.REPORT_STATUS_UPDATED,
                        adminId, REFERENCE_REPORT, loaded.getId().toString(), params, null);
                return loaded;
            });
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new AppException(CommonErrorCode.CONFLICT);
        }
        Report updated = Objects.requireNonNull(report);
        return ReportMapper.toAdmin(updated, usersOf(List.of(updated)));
    }

    @Override
    @Transactional(readOnly = true)
    public ReportStatisticsResponse getStatistics() {
        // Đủ mọi khóa kể cả khi bằng 0: trang quản trị vẽ biểu đồ không phải tự bù khóa thiếu
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (ReportStatus status : ReportStatus.values()) {
            byStatus.put(status.name(), 0L);
        }
        Map<String, Long> byType = new LinkedHashMap<>();
        for (ReportType type : ReportType.values()) {
            byType.put(type.name(), 0L);
        }
        long total = 0;
        for (StatusTypeCount row : reportRepository.countByStatusAndType()) {
            byStatus.merge(row.getStatus().name(), row.getTotal(), Long::sum);
            byType.merge(row.getType().name(), row.getTotal(), Long::sum);
            total += row.getTotal();
        }
        return ReportStatisticsResponse.builder()
                .total(total)
                .byStatus(byStatus)
                .byType(byType)
                .byMonth(lastTwelveMonths())
                .build();
    }

    // 12 tháng tính cả tháng hiện tại theo giờ Việt Nam, cũ -> mới; tháng không có dòng nào thì count = 0
    List<MonthlyCountResponse> lastTwelveMonths() {
        YearMonth current = YearMonth.from(TimeUtils.now(clock).atZone(ApiConstants.VIETNAM_ZONE));
        YearMonth first = current.minusMonths(STATISTIC_MONTHS - 1L);
        LocalDateTime since = first.atDay(1).atStartOfDay();
        Map<String, Long> counts = new HashMap<>();
        for (MonthCount row : reportRepository.countByMonthSince(since)) {
            counts.put(row.getMonth(), row.getTotal());
        }
        List<MonthlyCountResponse> months = new ArrayList<>(STATISTIC_MONTHS);
        for (int i = 0; i < STATISTIC_MONTHS; i++) {
            String month = first.plusMonths(i).format(MONTH);
            months.add(new MonthlyCountResponse(month, counts.getOrDefault(month, 0L)));
        }
        return months;
    }

    private void refundDailyQuota(String key) {
        try {
            redis.opsForValue().decrement(key);
        } catch (Exception e) {
            // Không trả được lượt chỉ làm người dùng mất một lượt hôm nay, không che lỗi gốc
            log.warn("Cannot refund report quota {}: {}", key, e.getMessage());
        }
    }

    // Bỏ link trùng, giữ thứ tự app gửi; mỗi link phải là ảnh trong thư mục của chính người gửi
    private List<String> validateAttachments(List<String> attachments, String me) {
        if (attachments == null || attachments.isEmpty()) {
            return new ArrayList<>();
        }
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String url : attachments) {
            String trimmed = url.trim();
            cloudinaryClient.publicIdFromUrl(trimmed, attachmentFolder(me));
            unique.add(trimmed);
        }
        return new ArrayList<>(unique);
    }

    private String attachmentFolder(String userId) {
        return cloudinaryProperties.getReportFolderPrefix() + "/" + userId;
    }

    private String statusLabel(ReportStatus status) {
        String key = "report.status." + status.name();
        return messageSource.getMessage(key, null, status.name(), pushLocale);
    }

    // Người gửi và admin xử lý của cả trang: một truy vấn IN
    private Map<String, UserSummaryResponse> usersOf(List<Report> reports) {
        Set<String> ids = new LinkedHashSet<>();
        for (Report report : reports) {
            ids.add(report.getReporterId());
            if (report.getHandledBy() != null) {
                ids.add(report.getHandledBy());
            }
        }
        return ids.isEmpty() ? Map.of() : userCopyService.summaries(ids);
    }

    private Report load(Long id) {
        return reportRepository.findById(id).orElseThrow(() -> new AppException(SocialErrorCode.REPORT_NOT_FOUND));
    }
}
