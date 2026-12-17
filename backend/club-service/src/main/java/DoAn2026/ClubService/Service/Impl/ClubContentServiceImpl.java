package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Configuration.ClubServiceProperties.CloudinaryProperties;
import DoAn2026.ClubService.Configuration.ClubServiceProperties.ClubProperties;
import DoAn2026.ClubService.Dto.Request.ClubPostRequest;
import DoAn2026.ClubService.Dto.Request.ClubScheduleRequest;
import DoAn2026.ClubService.Dto.Response.ClubPostResponse;
import DoAn2026.ClubService.Dto.Response.ClubScheduleResponse;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Entity.ClubPost;
import DoAn2026.ClubService.Entity.ClubTrainingSchedule;
import DoAn2026.ClubService.Enums.ClubNotificationType;
import DoAn2026.ClubService.Enums.ClubPermission;
import DoAn2026.ClubService.Event.ClubEventPublisher;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Mapper.ClubMapper;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Repository.ClubPostRepository;
import DoAn2026.ClubService.Repository.ClubScheduleRepository;
import DoAn2026.ClubService.Service.ClubContentService;
import DoAn2026.ClubService.Service.ClubPermissionService;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.ClubService.Utils.ScheduleUtils;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UploadSignatureResponse;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Exception.CommonErrorCode;
import DoAn2026.Common.Media.CloudinaryClient;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.TextUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Nội dung của CLB: bài đăng và lịch tập định kỳ. Gộp ClubPostServiceImpl và ClubScheduleServiceImpl.
 */
@Service
public class ClubContentServiceImpl implements ClubContentService {

    public static final String REFERENCE_CLUB_POST = "CLUB_POST";

    private final ClubPostRepository postRepository;
    private final ClubMemberRepository memberRepository;
    private final ClubPermissionService permissionService;
    private final ClubUserCopyService userCopyService;
    private final CloudinaryClient cloudinaryClient;
    private final ClubEventPublisher eventPublisher;
    private final CloudinaryProperties cloudinaryProperties;
    private final ClubProperties clubProperties;
    private final TransactionTemplate transaction;
    private final ClubScheduleRepository scheduleRepository;
    private final Clock clock;

    public ClubContentServiceImpl(ClubPostRepository postRepository,
                                  ClubMemberRepository memberRepository,
                                  ClubPermissionService permissionService,
                                  ClubUserCopyService userCopyService,
                                  CloudinaryClient cloudinaryClient,
                                  ClubEventPublisher eventPublisher,
                                  CloudinaryProperties cloudinaryProperties,
                                  ClubProperties clubProperties,
                                  ClubScheduleRepository scheduleRepository,
                                  Clock clock,
                                  PlatformTransactionManager transactionManager) {
        this.postRepository = postRepository;
        this.memberRepository = memberRepository;
        this.permissionService = permissionService;
        this.userCopyService = userCopyService;
        this.cloudinaryClient = cloudinaryClient;
        this.eventPublisher = eventPublisher;
        this.cloudinaryProperties = cloudinaryProperties;
        this.clubProperties = clubProperties;
        this.scheduleRepository = scheduleRepository;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ClubPostResponse> getPosts(String clubId, int page, int size) {
        ClubMember viewer = permissionService.require(clubId, SecurityUtils.getCurrentUserId(), ClubPermission.CLUB_VIEW);
        Page<ClubPost> posts = postRepository.findByClubIdOrderByPinnedDescCreatedAtDescIdAsc(clubId, PageRequest.of(page, size));
        // Tác giả của cả trang: một truy vấn IN
        Map<String, UserSummaryResponse> authors = posts.isEmpty() ? Map.of()
                : userCopyService.summaries(posts.getContent().stream().map(ClubPost::getAuthorId).distinct().toList());
        boolean editable = permissionService.has(viewer, ClubPermission.CONTENT_MANAGE);
        return PageResponse.from(posts.map(p -> ClubMapper.toPost(p, authors, editable)));
    }

    @Override
    @Transactional
    public ClubPostResponse createPost(String clubId, ClubPostRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        permissionService.require(clubId, me, ClubPermission.CONTENT_MANAGE);
        Club club = permissionService.requireActiveClub(clubId);
        boolean pinned = Boolean.TRUE.equals(request.getPinned());
        if (pinned) {
            requirePinnedSlot(clubId);
        }
        ClubPost post = ClubPost.builder().clubId(clubId).authorId(me).build();
        apply(post, request, clubId);
        post.setPinned(pinned);
        ClubPost saved = postRepository.saveAndFlush(post);
        if (Boolean.TRUE.equals(request.getNotifyMembers())) {
            eventPublisher.notify(club, ClubNotificationType.NEW_POST, me, memberRepository.findUserIdsByClubId(clubId),
                    REFERENCE_CLUB_POST, saved.getId().toString(), Map.of("postTitle", saved.getTitle()));
        }
        return toResponse(saved);
    }

    /**
     * Hai người quản lý cùng sửa một bài: @Version chặn người lưu sau (lỗi xảy ra lúc commit nên bắt ngoài
     * transaction) và trả CONFLICT. notifyMembers bị bỏ qua khi sửa (không báo lại mỗi lần chỉnh chữ).
     */
    @Override
    public ClubPostResponse updatePost(String clubId, Long postId, ClubPostRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        try {
            ClubPost post = transaction.execute(status -> {
                permissionService.require(clubId, me, ClubPermission.CONTENT_MANAGE);
                ClubPost loaded = load(clubId, postId);
                boolean pinned = Boolean.TRUE.equals(request.getPinned());
                if (pinned && !loaded.isPinned()) {
                    requirePinnedSlot(clubId);
                }
                String oldImage = loaded.getImagePublicId();
                apply(loaded, request, clubId);
                loaded.setPinned(pinned);
                if (oldImage != null && !oldImage.equals(loaded.getImagePublicId())) {
                    cloudinaryClient.deleteImageAfterCommit(oldImage);
                }
                return loaded;
            });
            return toResponse(Objects.requireNonNull(post));
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new AppException(CommonErrorCode.CONFLICT);
        }
    }

    @Override
    @Transactional
    public void deletePost(String clubId, Long postId) {
        permissionService.require(clubId, SecurityUtils.getCurrentUserId(), ClubPermission.CONTENT_MANAGE);
        ClubPost post = load(clubId, postId);
        postRepository.delete(post);
        cloudinaryClient.deleteImageAfterCommit(post.getImagePublicId());
    }

    @Override
    @Transactional(readOnly = true)
    public UploadSignatureResponse createImageSignature(String clubId) {
        permissionService.require(clubId, SecurityUtils.getCurrentUserId(), ClubPermission.CONTENT_MANAGE);
        return cloudinaryClient.sign(imageFolder(clubId));
    }

    // Ghim quá nhiều thì mục Hoạt động chỉ còn bài ghim, không thấy bài mới
    private void requirePinnedSlot(String clubId) {
        int max = clubProperties.getMaxPinnedPosts();
        if (postRepository.countByClubIdAndPinnedTrue(clubId) >= max) {
            throw new AppException(ClubErrorCode.PINNED_POST_LIMIT_EXCEEDED, max);
        }
    }

    private void apply(ClubPost post, ClubPostRequest request, String clubId) {
        String imagePublicId = TextUtils.trimToNull(request.getImagePublicId());
        String imageUrl = TextUtils.trimToNull(request.getImageUrl());
        if (imagePublicId != null) {
            cloudinaryClient.validateImage(imageUrl, imagePublicId, imageFolder(clubId));
        }
        post.setTitle(request.getTitle().trim());
        post.setContent(request.getContent().trim());
        post.setImagePublicId(imagePublicId);
        post.setImageUrl(imageUrl);
    }

    // Bài của CLB khác cũng trả NOT_FOUND
    private ClubPost load(String clubId, Long postId) {
        return postRepository.findByIdAndClubId(postId, clubId)
                .orElseThrow(() -> new AppException(ClubErrorCode.POST_NOT_FOUND));
    }

    // Chỉ người quản lý (Collaborator trở lên) gọi được create/update nên editable luôn true ở đây
    private ClubPostResponse toResponse(ClubPost post) {
        return ClubMapper.toPost(post, userCopyService.summaries(List.of(post.getAuthorId())), true);
    }

    private String imageFolder(String clubId) {
        return cloudinaryProperties.getClubFolderPrefix() + "/" + clubId + "/" + clubProperties.getPostFolderSuffix();
    }

    // ---------- Lịch tập định kỳ (trước đây ClubScheduleService) ----------

    // Lịch đã tắt chỉ người quản lý thấy (để bật lại); thành viên chỉ thấy lịch đang áp dụng
    @Override
    @Transactional(readOnly = true)
    public List<ClubScheduleResponse> getSchedules(String clubId, boolean includeInactive) {
        ClubMember viewer = permissionService.require(clubId, SecurityUtils.getCurrentUserId(), ClubPermission.CLUB_VIEW);
        boolean all = includeInactive && permissionService.has(viewer, ClubPermission.CONTENT_MANAGE);
        List<ClubTrainingSchedule> schedules = all
                ? scheduleRepository.findByClubIdOrderByDayOfWeekAscStartTimeAscIdAsc(clubId)
                : scheduleRepository.findByClubIdAndActiveTrueOrderByDayOfWeekAscStartTimeAscIdAsc(clubId);
        LocalDateTime now = TimeUtils.now(clock);
        return schedules.stream().map(s -> ClubMapper.toSchedule(s, now)).toList();
    }

    @Override
    @Transactional
    public ClubScheduleResponse createSchedule(String clubId, ClubScheduleRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        permissionService.require(clubId, me, ClubPermission.CONTENT_MANAGE);
        int max = clubProperties.getMaxSchedulesPerClub();
        if (scheduleRepository.countByClubId(clubId) >= max) {
            throw new AppException(ClubErrorCode.SCHEDULE_LIMIT_EXCEEDED, max);
        }
        ClubTrainingSchedule schedule = ClubTrainingSchedule.builder().clubId(clubId).createdBy(me).build();
        applySchedule(schedule, request);
        return ClubMapper.toSchedule(scheduleRepository.save(schedule), TimeUtils.now(clock));
    }

    @Override
    @Transactional
    public ClubScheduleResponse updateSchedule(String clubId, Long scheduleId, ClubScheduleRequest request) {
        permissionService.require(clubId, SecurityUtils.getCurrentUserId(), ClubPermission.CONTENT_MANAGE);
        ClubTrainingSchedule schedule = loadSchedule(clubId, scheduleId);
        applySchedule(schedule, request);
        return ClubMapper.toSchedule(schedule, TimeUtils.now(clock));
    }

    @Override
    @Transactional
    public void deleteSchedule(String clubId, Long scheduleId) {
        permissionService.require(clubId, SecurityUtils.getCurrentUserId(), ClubPermission.CONTENT_MANAGE);
        scheduleRepository.delete(loadSchedule(clubId, scheduleId));
    }

    private void applySchedule(ClubTrainingSchedule schedule, ClubScheduleRequest request) {
        schedule.setTitle(request.getTitle().trim());
        schedule.setDayOfWeek(request.getDayOfWeek().shortValue());
        schedule.setStartTime(ScheduleUtils.parseTime(request.getStartTime()));
        schedule.setDurationMinutes(request.getDurationMinutes().shortValue());
        schedule.setLocationName(request.getLocationName().trim());
        schedule.setLatitude(request.getLatitude());
        schedule.setLongitude(request.getLongitude());
        schedule.setNote(TextUtils.trimToNull(request.getNote()));
        schedule.setActive(request.getActive() == null || request.getActive());
    }

    private ClubTrainingSchedule loadSchedule(String clubId, Long scheduleId) {
        return scheduleRepository.findByIdAndClubId(scheduleId, clubId)
                .orElseThrow(() -> new AppException(ClubErrorCode.SCHEDULE_NOT_FOUND));
    }
}
