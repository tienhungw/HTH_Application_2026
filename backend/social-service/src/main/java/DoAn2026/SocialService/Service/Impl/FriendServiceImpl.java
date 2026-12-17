package DoAn2026.SocialService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.SocialProperties;
import DoAn2026.SocialService.Dto.Request.SendFriendRequestRequest;
import DoAn2026.SocialService.Dto.Response.CreationResult;
import DoAn2026.SocialService.Dto.Response.FriendRequestResponse;
import DoAn2026.SocialService.Dto.Response.FriendResponse;
import DoAn2026.SocialService.Dto.Response.FriendshipCheckResponse;
import DoAn2026.SocialService.Dto.Response.RelationshipResponse;
import DoAn2026.SocialService.Dto.Response.UserSearchItemResponse;
import DoAn2026.SocialService.Entity.Friendship;
import DoAn2026.SocialService.Entity.SocialUser;
import DoAn2026.SocialService.Enums.NotificationType;
import DoAn2026.SocialService.Enums.RelationshipStatus;
import DoAn2026.SocialService.Event.SocialEventPublisher;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import DoAn2026.SocialService.Mapper.SocialMapper;
import DoAn2026.SocialService.Repository.FriendshipRepository;
import DoAn2026.SocialService.Repository.NotificationRepository;
import DoAn2026.SocialService.Repository.RunInvitationRepository;
import DoAn2026.SocialService.Repository.SocialUserRepository;
import DoAn2026.SocialService.Service.FriendService;
import DoAn2026.SocialService.Service.NotificationService;
import DoAn2026.SocialService.Service.RealtimePublisher;
import DoAn2026.SocialService.Service.UserCopyService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class FriendServiceImpl implements FriendService {

    static final String REFERENCE_USER = "USER";

    private final FriendshipRepository friendshipRepository;
    private final SocialUserRepository userRepository;
    private final RunInvitationRepository runInvitationRepository;
    private final NotificationRepository notificationRepository;
    private final UserCopyService userCopyService;
    private final NotificationService notificationService;
    private final RealtimePublisher realtimePublisher;
    private final SocialEventPublisher eventPublisher;
    private final SocialProperties properties;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public FriendServiceImpl(FriendshipRepository friendshipRepository,
                             SocialUserRepository userRepository,
                             RunInvitationRepository runInvitationRepository,
                             NotificationRepository notificationRepository,
                             UserCopyService userCopyService,
                             NotificationService notificationService,
                             RealtimePublisher realtimePublisher,
                             SocialEventPublisher eventPublisher,
                             SocialProperties properties,
                             Clock clock,
                             PlatformTransactionManager transactionManager) {
        this.friendshipRepository = friendshipRepository;
        this.userRepository = userRepository;
        this.runInvitationRepository = runInvitationRepository;
        this.notificationRepository = notificationRepository;
        this.userCopyService = userCopyService;
        this.notificationService = notificationService;
        this.realtimePublisher = realtimePublisher;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /**
     * Hai người gửi lời mời cho nhau cùng lúc: unique ux_friendships_pair chặn một bên. Lỗi unique làm hỏng
     * transaction hiện tại, nên đọc lại dòng của cặp trong transaction mới và xử lý lại (lúc này sẽ tự chấp nhận).
     */
    @Override
    public CreationResult<FriendRequestResponse> sendRequest(SendFriendRequestRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        String target = request.getTargetUserId();
        if (me.equals(target)) {
            throw new AppException(SocialErrorCode.CANNOT_TARGET_SELF);
        }
        try {
            return transaction.execute(status -> attemptSend(me, target));
        } catch (DataIntegrityViolationException e) {
            return transaction.execute(status -> attemptSend(me, target));
        }
    }

    private CreationResult<FriendRequestResponse> attemptSend(String me, String target) {
        userCopyService.requireAvailable(me);
        SocialUser targetUser = userCopyService.requireAvailable(target);
        UserSummaryResponse targetSummary = userCopyService.summary(targetUser);

        Friendship existing = friendshipRepository.findPair(me, target).orElse(null);
        if (existing != null) {
            if (existing.isAccepted()) {
                throw new AppException(SocialErrorCode.ALREADY_FRIENDS);
            }
            if (existing.isRequestedBy(me)) {
                throw new AppException(SocialErrorCode.FRIEND_REQUEST_ALREADY_SENT);
            }
            // Người kia đã mời mình trước: cả hai đều muốn kết bạn nên chấp nhận luôn
            accept(existing, target, me);
            return new CreationResult<>(SocialMapper.toFriendRequest(existing, me, targetSummary), false);
        }

        ensureBelowFriendLimit(me);
        ensureBelowFriendLimit(target);
        if (friendshipRepository.countPendingSent(me) >= properties.getMaxPendingSentRequests()) {
            throw new AppException(SocialErrorCode.PENDING_REQUEST_LIMIT_EXCEEDED, properties.getMaxPendingSentRequests());
        }

        Friendship friendship = friendshipRepository.saveAndFlush(Friendship.request(me, target));
        notificationService.notify(List.of(target), NotificationType.FRIEND_REQUEST_RECEIVED, me, REFERENCE_USER,
                me.toString(), actorParams(me), null);
        eventPublisher.publishFriendRequestSent(me, target, friendship.getCreatedAt());
        return new CreationResult<>(SocialMapper.toFriendRequest(friendship, me, targetSummary), true);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FriendRequestResponse> getReceivedRequests(int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        return toRequestPage(friendshipRepository.findReceivedRequests(me, PageRequest.of(page, size)), me);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FriendRequestResponse> getSentRequests(int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        return toRequestPage(friendshipRepository.findSentRequests(me, PageRequest.of(page, size)), me);
    }

    @Override
    @Transactional
    public FriendResponse acceptRequest(String requesterId) {
        String me = SecurityUtils.getCurrentUserId();
        Friendship friendship = findPendingRequest(requesterId, me);
        accept(friendship, requesterId, me);
        return SocialMapper.toFriend(friendship, userCopyService.summaries(List.of(requesterId)).get(requesterId),
                realtimePublisher.isOnline(requesterId));
    }

    // Không báo cho người gửi: tránh gây khó xử, lời mời chỉ đơn giản là không còn
    @Override
    @Transactional
    public void declineRequest(String requesterId) {
        String me = SecurityUtils.getCurrentUserId();
        friendshipRepository.delete(findPendingRequest(requesterId, me));
    }

    @Override
    @Transactional
    public void cancelRequest(String targetUserId) {
        String me = SecurityUtils.getCurrentUserId();
        friendshipRepository.delete(findPendingRequest(me, targetUserId));
        // Thông báo "có lời mời kết bạn" chưa đọc của người kia không còn đúng nữa
        notificationRepository.deleteUnread(targetUserId, me, NotificationType.FRIEND_REQUEST_RECEIVED);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FriendResponse> getFriends(String keyword, int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        Page<Friendship> friendships = friendshipRepository.findFriends(me, TextUtils.likePattern(keyword),
                PageRequest.of(page, size));
        Map<String, UserSummaryResponse> users = userCopyService.summaries(
                friendships.getContent().stream().map(f -> f.otherUserOf(me)).toList());
        return PageResponse.from(friendships.map(f -> {
            String other = f.otherUserOf(me);
            return SocialMapper.toFriend(f, users.get(other), realtimePublisher.isOnline(other));
        }));
    }

    /**
     * Cuộc trò chuyện giữ nguyên (vẫn đọc được tin cũ, không gửi được tin mới); lời mời chạy đang chờ bị hủy.
     */
    @Override
    @Transactional
    public void unfriend(String friendUserId) {
        String me = SecurityUtils.getCurrentUserId();
        Friendship friendship = friendshipRepository.findPair(me, friendUserId)
                .filter(Friendship::isAccepted)
                .orElseThrow(() -> new AppException(SocialErrorCode.NOT_FRIENDS));
        friendshipRepository.delete(friendship);
        runInvitationRepository.cancelPendingBetween(me, friendUserId, TimeUtils.now(clock));
    }

    // ---------- Tìm người, quan hệ ----------

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserSearchItemResponse> searchUsers(String keyword, boolean excludeFriends, int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        String pattern = TextUtils.likePattern(keyword);
        Page<SocialUser> users = excludeFriends
                ? userRepository.searchActiveNonFriends(me, pattern, PageRequest.of(page, size))
                : userRepository.searchActive(me, pattern, PageRequest.of(page, size));

        // Quan hệ của cả trang bằng một truy vấn, không truy vấn theo từng người
        List<String> ids = users.getContent().stream().map(SocialUser::getUserId).toList();
        Map<String, Friendship> byOther = new HashMap<>();
        if (!ids.isEmpty()) {
            friendshipRepository.findAllBetween(me, ids).forEach(f -> byOther.put(f.otherUserOf(me), f));
        }
        return PageResponse.from(users.map(user -> UserSearchItemResponse.builder()
                .user(userCopyService.summary(user))
                .relationship(SocialMapper.relationshipOf(me, user.getUserId(), byOther.get(user.getUserId())))
                .build()));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserSearchItemResponse> suggestUsers(int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        List<String> myFriends = friendshipRepository.findFriendIds(me);
        // IN () không hợp lệ trong SQL: chưa có bạn thì thay bằng một id không bao giờ tồn tại
        Page<SocialUser> users = userRepository.findSuggestions(me, myFriends.isEmpty() ? List.of(Ids.NIL) : myFriends,
                PageRequest.of(page, size));
        // Đã loại mọi người có quan hệ với mình nên quan hệ luôn là NONE
        return PageResponse.from(users.map(user -> UserSearchItemResponse.builder()
                .user(userCopyService.summary(user))
                .relationship(RelationshipStatus.NONE)
                .build()));
    }

    @Override
    @Transactional(readOnly = true)
    public RelationshipResponse getRelationship(String userId) {
        String me = SecurityUtils.getCurrentUserId();
        SocialUser user = userCopyService.requireExisting(userId);
        if (!me.equals(userId) && !user.isActive()) {
            throw new AppException(SocialErrorCode.USER_NOT_FOUND);
        }
        Friendship friendship = me.equals(userId) ? null : friendshipRepository.findPair(me, userId).orElse(null);
        RelationshipStatus relationship = SocialMapper.relationshipOf(me, userId, friendship);
        return RelationshipResponse.builder()
                .user(userCopyService.summary(user))
                .relationship(relationship)
                .friendCount(friendshipRepository.countFriends(userId))
                .friendsSince(relationship == RelationshipStatus.FRIEND ? friendship.getAcceptedAt() : null)
                .build();
    }

    // ---------- Cho service khác (/internal/social) ----------

    @Override
    @Transactional(readOnly = true)
    public FriendshipCheckResponse checkFriendship(String userA, String userB) {
        // Một người không phải bạn của chính mình
        boolean friends = !userA.equals(userB) && friendshipRepository.areFriends(userA, userB);
        return new FriendshipCheckResponse(friends);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> getFriendIds(String userId) {
        List<String> ids = friendshipRepository.findFriendIds(userId);
        // Số bạn đã bị chặn ở max-friends khi kết bạn; cắt thêm ở đây để response không bao giờ quá lớn
        return ids.size() <= properties.getMaxFriends() ? ids : ids.subList(0, properties.getMaxFriends());
    }

    private void accept(Friendship friendship, String requesterId, String accepterId) {
        ensureBelowFriendLimit(requesterId);
        ensureBelowFriendLimit(accepterId);
        LocalDateTime now = TimeUtils.now(clock);
        friendship.accept(now);
        friendshipRepository.save(friendship);
        notificationService.notify(List.of(requesterId), NotificationType.FRIEND_REQUEST_ACCEPTED, accepterId,
                REFERENCE_USER, accepterId.toString(), actorParams(accepterId), null);
        eventPublisher.publishFriendRequestAccepted(requesterId, accepterId, now);
    }

    // Lời mời PENDING do requesterId gửi cho targetId
    private Friendship findPendingRequest(String requesterId, String targetId) {
        return friendshipRepository.findPair(requesterId, targetId)
                .filter(f -> !f.isAccepted() && f.isRequestedBy(requesterId))
                .orElseThrow(() -> new AppException(SocialErrorCode.FRIEND_REQUEST_NOT_FOUND));
    }

    private void ensureBelowFriendLimit(String userId) {
        if (friendshipRepository.countFriends(userId) >= properties.getMaxFriends()) {
            throw new AppException(SocialErrorCode.FRIEND_LIMIT_EXCEEDED, properties.getMaxFriends());
        }
    }

    private Map<String, String> actorParams(String actorId) {
        return Map.of("actorName", userCopyService.displayNameOf(userCopyService.load(List.of(actorId)).get(actorId)));
    }

    private PageResponse<FriendRequestResponse> toRequestPage(Page<Friendship> page, String me) {
        Map<String, UserSummaryResponse> users = userCopyService.summaries(
                page.getContent().stream().map(f -> f.otherUserOf(me)).toList());
        return PageResponse.from(page.map(f -> SocialMapper.toFriendRequest(f, me, users.get(f.otherUserOf(me)))));
    }
}
