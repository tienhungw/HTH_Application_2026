package DoAn2026.UserService.Service.Impl;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.UserService.Dto.Response.AdminUserDetailResponse;
import DoAn2026.UserService.Dto.Response.AdminUserSummaryResponse;
import DoAn2026.UserService.Dto.Response.UserStatisticsResponse.MonthlyCount;
import DoAn2026.UserService.Dto.Response.UserStatisticsResponse;
import DoAn2026.UserService.Entity.UserProfile;
import DoAn2026.UserService.Exception.UserErrorCode;
import DoAn2026.UserService.Mapper.UserMapper;
import DoAn2026.UserService.Repository.EmergencyContactRepository;
import DoAn2026.UserService.Repository.UserProfileRepository;
import DoAn2026.UserService.Repository.UserProfileSpecifications;
import DoAn2026.UserService.Service.AdminUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminUserServiceImpl implements AdminUserService {

    static final int STATISTIC_MONTHS = 12;
    static final List<String> GENDER_KEYS = List.of("MALE", "FEMALE", "OTHER", "UNKNOWN");
    static final List<String> AGE_GROUP_KEYS = List.of("UNDER_18", "18_24", "25_34", "35_44", "45_54", "55_PLUS", "UNKNOWN");
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");

    private final UserProfileRepository userProfileRepository;
    private final EmergencyContactRepository emergencyContactRepository;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminUserSummaryResponse> searchUsers(String keyword, AccountStatus status, Boolean onboardingCompleted,
                                                              int page, int size, String sortBy, String direction) {
        Specification<UserProfile> spec = Specification.where(UserProfileSpecifications.keyword(keyword))
                .and(UserProfileSpecifications.status(status))
                .and(UserProfileSpecifications.onboardingCompleted(onboardingCompleted));
        // sortBy/direction đã được giới hạn bằng @Pattern ở controller
        Sort sort = Sort.by(Sort.Direction.fromString(direction), sortBy).and(Sort.by("userId"));
        return PageResponse.from(userProfileRepository.findAll(spec, PageRequest.of(page, size, sort))
                .map(UserMapper::toAdminSummary));
    }

    @Override
    @Transactional(readOnly = true)
    public AdminUserDetailResponse getUserDetail(String userId) {
        return userProfileRepository.findById(userId)
                .map(profile -> UserMapper.toAdminDetail(profile, emergencyContactRepository.countByUserProfileUserId(userId)))
                .orElseThrow(() -> new AppException(UserErrorCode.USER_NOT_FOUND));
    }

    @Override
    @Transactional(readOnly = true)
    public UserStatisticsResponse getStatistics() {
        Map<AccountStatus, Long> byStatus = new EnumMap<>(AccountStatus.class);
        userProfileRepository.countByAccountStatus().forEach(row -> byStatus.put(row.getStatus(), row.getTotal()));
        long active = byStatus.getOrDefault(AccountStatus.ACTIVE, 0L);
        long locked = byStatus.getOrDefault(AccountStatus.LOCKED, 0L);
        long pending = byStatus.getOrDefault(AccountStatus.PENDING_VERIFICATION, 0L);
        long total = active + locked + pending;
        long onboarded = userProfileRepository.countByOnboardingCompletedAtIsNotNullAndAccountStatusNot(AccountStatus.DELETED);

        return UserStatisticsResponse.builder()
                .totalUsers(total)
                .activeUsers(active)
                .lockedUsers(locked)
                .pendingUsers(pending)
                .onboardingCompletedUsers(onboarded)
                .onboardingCompletionRate(percentage(onboarded, total))
                .newUsersByMonth(newUsersByMonth())
                .genderDistribution(withAllKeys(GENDER_KEYS, userProfileRepository.countByGender()))
                .ageGroups(withAllKeys(AGE_GROUP_KEYS, userProfileRepository.countByAgeGroup()))
                .build();
    }

    /**
     * 12 tháng gần nhất theo giờ Việt Nam. Database chỉ trả tháng có dữ liệu nên phải tự điền
     * tháng trống bằng 0, để biểu đồ phía admin không bị đứt đoạn.
     */
    private List<MonthlyCount> newUsersByMonth() {
        YearMonth current = YearMonth.now(ApiConstants.VIETNAM_ZONE);
        YearMonth first = current.minusMonths(STATISTIC_MONTHS - 1L);
        LocalDateTime from = first.atDay(1).atStartOfDay();

        Map<String, Long> counts = userProfileRepository.countNewUsersByMonth(from).stream()
                .collect(Collectors.toMap(UserProfileRepository.MonthCount::getMonth,
                        UserProfileRepository.MonthCount::getTotal, Long::sum));

        List<MonthlyCount> result = new ArrayList<>();
        for (YearMonth month = first; !month.isAfter(current); month = month.plusMonths(1)) {
            String key = month.format(MONTH_FORMAT);
            result.add(new MonthlyCount(key, counts.getOrDefault(key, 0L)));
        }
        return result;
    }

    // Luôn trả đủ các khóa (giá trị 0 nếu không có ai) để phía giao diện không phải kiểm tra thiếu khóa
    private static Map<String, Long> withAllKeys(List<String> keys, List<UserProfileRepository.LabelCount> rows) {
        Map<String, Long> result = new LinkedHashMap<>();
        keys.forEach(key -> result.put(key, 0L));
        rows.forEach(row -> result.merge(row.getLabel(), row.getTotal(), Long::sum));
        return result;
    }

    private static BigDecimal percentage(long part, long total) {
        if (total == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(part * 100L).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }
}
