package DoAn2026.SocialService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Dto.CursorPageResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Media.CloudinaryClient;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.Common.Utils.TransactionUtils;
import DoAn2026.SocialService.Client.RunSummaryClient;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.PushProperties;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.SocialProperties;
import DoAn2026.SocialService.Dto.Realtime.RealtimeMessageEvent;
import DoAn2026.SocialService.Dto.Request.SendMessageRequest;
import DoAn2026.SocialService.Dto.Request.UploadSignatureRequest;
import DoAn2026.SocialService.Dto.Response.CreationResult;
import DoAn2026.SocialService.Dto.Response.MediaUploadSignatureResponse;
import DoAn2026.SocialService.Dto.Response.MessageResponse;
import DoAn2026.SocialService.Entity.Conversation;
import DoAn2026.SocialService.Entity.Message;
import DoAn2026.SocialService.Entity.RouteSnapshot;
import DoAn2026.SocialService.Entity.SocialUser;
import DoAn2026.SocialService.Enums.MediaKind;
import DoAn2026.SocialService.Enums.MessageType;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import DoAn2026.SocialService.Mapper.SocialMapper;
import DoAn2026.SocialService.Repository.ConversationRepository;
import DoAn2026.SocialService.Repository.FriendshipRepository;
import DoAn2026.SocialService.Repository.MessageRepository;
import DoAn2026.SocialService.Service.MessageService;
import DoAn2026.SocialService.Service.PushService;
import DoAn2026.SocialService.Service.RealtimePublisher;
import DoAn2026.SocialService.Service.UserCopyService;
import org.springframework.context.MessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class MessageServiceImpl implements MessageService {

    static final String EVENT_MESSAGE_CREATED = "MESSAGE_CREATED";
    static final String EVENT_MESSAGE_RECALLED = "MESSAGE_RECALLED";
    static final String REFERENCE_CONVERSATION = "CONVERSATION";
    static final String PUSH_TYPE_CHAT = "CHAT_MESSAGE";
    private static final int PUSH_PREVIEW_LENGTH = 100;
    // Cloudinary không cho ký giới hạn dung lượng: app tự kiểm tra trước khi upload
    private static final long MAX_MEDIA_BYTES = 10L * 1024 * 1024;
    private static final String IMAGE_FORMATS = "jpg,jpeg,png,webp,heic";
    private static final String VOICE_FORMATS = "m4a,aac,mp3,wav,ogg";

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final FriendshipRepository friendshipRepository;
    private final UserCopyService userCopyService;
    private final RealtimePublisher realtimePublisher;
    private final PushService pushService;
    private final RunSummaryClient runSummaryClient;
    private final CloudinaryClient cloudinaryClient;
    private final ConversationAccess access;
    private final SocialProperties socialProperties;
    private final MessageSource messageSource;
    private final Clock clock;
    private final Locale pushLocale;
    private final TransactionTemplate transaction;

    public MessageServiceImpl(ConversationRepository conversationRepository,
                              MessageRepository messageRepository,
                              FriendshipRepository friendshipRepository,
                              UserCopyService userCopyService,
                              RealtimePublisher realtimePublisher,
                              PushService pushService,
                              RunSummaryClient runSummaryClient,
                              CloudinaryClient cloudinaryClient,
                              ConversationAccess access,
                              SocialProperties socialProperties,
                              MessageSource messageSource,
                              PushProperties pushProperties,
                              Clock clock,
                              PlatformTransactionManager transactionManager) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.friendshipRepository = friendshipRepository;
        this.userCopyService = userCopyService;
        this.realtimePublisher = realtimePublisher;
        this.pushService = pushService;
        this.runSummaryClient = runSummaryClient;
        this.cloudinaryClient = cloudinaryClient;
        this.access = access;
        this.socialProperties = socialProperties;
        this.messageSource = messageSource;
        this.clock = clock;
        this.pushLocale = Locale.forLanguageTag(pushProperties.getDefaultLanguage());
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /**
     * Phân trang theo seq thay cho OFFSET: tin mới tới không làm lệch trang đang xem.
     * Lấy limit + 1 tin để biết còn tin cũ hơn không; trả theo thứ tự cũ -> mới cho app dễ hiển thị.
     */
    @Override
    @Transactional(readOnly = true)
    public CursorPageResponse<MessageResponse> getMessages(String conversationId, Long beforeSeq, int limit) {
        String me = SecurityUtils.getCurrentUserId();
        access.loadMember(conversationId, me);
        long before = beforeSeq == null ? Long.MAX_VALUE : beforeSeq;
        List<Message> newestFirst = messageRepository.findByConversationIdAndSeqLessThanOrderBySeqDesc(
                conversationId, before, PageRequest.of(0, limit + 1));
        boolean hasMore = newestFirst.size() > limit;
        List<Message> page = new ArrayList<>(hasMore ? newestFirst.subList(0, limit) : newestFirst);
        Long nextCursor = hasMore ? page.get(page.size() - 1).getSeq() : null;
        Collections.reverse(page);
        return CursorPageResponse.<MessageResponse>builder()
                .items(page.stream().map(SocialMapper::toMessage).toList())
                .nextCursor(nextCursor)
                .hasMore(hasMore)
                .build();
    }

    @Override
    public CreationResult<MessageResponse> sendMessage(String conversationId, SendMessageRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        Conversation conversation = access.loadMember(conversationId, me);

        // App gửi lại khi mạng chập chờn: trả đúng tin đã lưu, không tạo tin trùng
        Message existing = messageRepository.findBySenderIdAndClientMessageId(me, request.getClientMessageId()).orElse(null);
        if (existing != null) {
            return duplicateOf(existing, conversationId);
        }

        String other = conversation.otherParticipant(me);
        if (!friendshipRepository.areFriends(me, other)) {
            throw new AppException(SocialErrorCode.NOT_FRIENDS);
        }
        userCopyService.requireAvailable(other);
        if (isMedia(request.getType())) {
            validateMedia(conversationId, me, request);
        }
        // Gọi Running Service trước khi mở transaction: không giữ khóa dòng trong lúc chờ HTTP
        RouteSnapshot route = request.getType() == MessageType.ROUTE
                ? runSummaryClient.getShareSummary(request.getRunId(), me)
                : null;

        try {
            Message message = transaction.execute(status -> persist(conversationId, me, other, request, route));
            return new CreationResult<>(SocialMapper.toMessage(message), true);
        } catch (DataIntegrityViolationException e) {
            // Hai request cùng clientMessageId chạy song song: unique ux_messages_client_id chặn request thứ hai
            Message duplicate = messageRepository.findBySenderIdAndClientMessageId(me, request.getClientMessageId())
                    .orElseThrow(() -> e);
            return duplicateOf(duplicate, conversationId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public MediaUploadSignatureResponse createMediaSignature(UploadSignatureRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        access.loadMember(request.getConversationId(), me);
        cloudinaryClient.requireConfigured();

        boolean image = request.getKind() == MediaKind.IMAGE;
        String resourceType = image ? CloudinaryClient.RESOURCE_IMAGE : CloudinaryClient.RESOURCE_VIDEO;
        String formats = image ? IMAGE_FORMATS : VOICE_FORMATS;
        return cloudinaryClient.sign(access.mediaFolder(request.getConversationId(), me), resourceType, formats, Map.of(),
                MediaUploadSignatureResponse.builder().resourceType(resourceType).maxFileSizeBytes(MAX_MEDIA_BYTES));
    }

    /**
     * Thu hồi xóa hẳn nội dung khỏi database. Tin không có hoặc của cuộc trò chuyện khác đều trả MESSAGE_NOT_FOUND
     * để không lộ tin của người khác. Không đổi last_message_id: hộp thư hiển thị "tin đã thu hồi".
     */
    @Override
    @Transactional
    public MessageResponse recallMessage(String messageId) {
        String me = SecurityUtils.getCurrentUserId();
        Message message = messageRepository.findByIdForUpdate(messageId)
                .orElseThrow(() -> new AppException(SocialErrorCode.MESSAGE_NOT_FOUND));
        Conversation conversation = conversationRepository.findById(message.getConversationId())
                .filter(c -> c.isParticipant(me))
                .orElseThrow(() -> new AppException(SocialErrorCode.MESSAGE_NOT_FOUND));
        if (!message.getSenderId().equals(me)) {
            throw new AppException(SocialErrorCode.MESSAGE_RECALL_NOT_ALLOWED);
        }
        if (message.isRecalled()) {
            throw new AppException(SocialErrorCode.MESSAGE_ALREADY_RECALLED);
        }
        LocalDateTime now = TimeUtils.now(clock);
        Duration window = socialProperties.getRecallWindow();
        if (message.getCreatedAt() != null && now.isAfter(message.getCreatedAt().plus(window))) {
            throw new AppException(SocialErrorCode.MESSAGE_RECALL_EXPIRED, window.toMinutes());
        }

        // recall() xóa mediaPublicId: lấy ra trước để còn xóa tệp trên Cloudinary
        String mediaPublicId = message.getMediaPublicId();
        String resourceType = message.getType() == MessageType.VOICE
                ? CloudinaryClient.RESOURCE_VIDEO : CloudinaryClient.RESOURCE_IMAGE;
        message.recall(now);

        MessageResponse response = SocialMapper.toMessage(message);
        RealtimeMessageEvent event = new RealtimeMessageEvent(EVENT_MESSAGE_RECALLED, response, message.getConversationId());
        TransactionUtils.runAfterCommit(() -> {
            for (String participant : conversation.participants()) {
                realtimePublisher.send(participant, RealtimePublisher.MESSAGES, event);
            }
            if (mediaPublicId != null) {
                cloudinaryClient.delete(mediaPublicId, resourceType);
            }
        });
        return response;
    }

    /**
     * Thẻ "Lời mời chạy": tin INVITE do người mời gửi, content = lời nhắn, snapshot = invitationId, giờ hẹn, cự ly và
     * đường đi của tuyến. Chưa có cuộc trò chuyện thì tạo. Chạy trong transaction của lời mời: lời mời lỗi thì không có thẻ.
     * Không push thêm (lời mời đã có thông báo RUN_INVITATION_RECEIVED riêng).
     */
    @Override
    public void postRunInvitation(DoAn2026.SocialService.Entity.RunInvitation invitation) {
        String inviter = invitation.getInviterId();
        String invitee = invitation.getInviteeId();
        Conversation pair = conversationRepository.findPair(inviter, invitee)
                .orElseGet(() -> conversationRepository.saveAndFlush(Conversation.between(inviter, invitee)));
        Conversation conversation = conversationRepository.findByIdForUpdate(pair.getId()).orElse(pair);
        LocalDateTime now = TimeUtils.now(clock);
        long seq = conversation.nextSeq();
        RouteSnapshot snapshot = RouteSnapshot.builder()
                .invitationId(invitation.getId())
                .scheduledAt(invitation.getScheduledAt())
                .distanceMeters(invitation.getRouteDistanceMeters() == null ? 0 : invitation.getRouteDistanceMeters())
                .polyline(invitation.getRoutePolyline())
                .build();
        Message message = messageRepository.save(Message.builder()
                .conversationId(conversation.getId())
                .seq(seq)
                .senderId(inviter)
                .clientMessageId(java.util.UUID.randomUUID().toString())
                .type(MessageType.INVITE)
                .content(invitation.getMessage())
                .routeSnapshot(snapshot)
                .build());
        conversation.setLastMessageId(message.getId());
        conversation.setLastMessageAt(now);
        conversation.markRead(inviter, seq);
        TransactionUtils.runAfterCommit(() -> {
            MessageResponse response = SocialMapper.toMessage(message);
            RealtimeMessageEvent event = new RealtimeMessageEvent(EVENT_MESSAGE_CREATED, response, message.getConversationId());
            realtimePublisher.send(inviter, RealtimePublisher.MESSAGES, event);
            realtimePublisher.send(invitee, RealtimePublisher.MESSAGES, event);
        });
    }

    // Chạy dưới khóa dòng của cuộc trò chuyện: seq liên tục, không trùng
    private Message persist(String conversationId, String me, String other, SendMessageRequest request, RouteSnapshot route) {
        Conversation conversation = access.loadMemberForUpdate(conversationId, me);
        LocalDateTime now = TimeUtils.now(clock);
        long seq = conversation.nextSeq();
        Message message = messageRepository.save(Message.builder()
                .conversationId(conversationId)
                .seq(seq)
                .senderId(me)
                .clientMessageId(request.getClientMessageId())
                .type(request.getType())
                .content(request.getType() == MessageType.TEXT ? request.getContent().trim() : null)
                .mediaUrl(isMedia(request.getType()) ? request.getMediaUrl().trim() : null)
                .mediaPublicId(isMedia(request.getType()) ? request.getMediaPublicId().trim() : null)
                .mediaDurationSec(request.getType() == MessageType.VOICE
                        ? request.getMediaDurationSeconds().shortValue() : null)
                .routeRunId(route == null ? null : request.getRunId())
                .routeSnapshot(route)
                .build());
        conversation.setLastMessageId(message.getId());
        conversation.setLastMessageAt(now);
        // Tin mình gửi thì mình đã đọc
        conversation.markRead(me, seq);

        TransactionUtils.runAfterCommit(() -> deliver(message, me, other));
        return message;
    }

    // Gửi cho cả hai người để các thiết bị khác của người gửi cũng thấy tin
    private void deliver(Message message, String sender, String recipient) {
        MessageResponse response = SocialMapper.toMessage(message);
        RealtimeMessageEvent event = new RealtimeMessageEvent(EVENT_MESSAGE_CREATED, response, message.getConversationId());
        realtimePublisher.send(sender, RealtimePublisher.MESSAGES, event);
        realtimePublisher.send(recipient, RealtimePublisher.MESSAGES, event);
        // Tin nhắn không vào bảng notifications (chat có số chưa đọc riêng); chỉ push khi người nhận không mở app
        if (!realtimePublisher.isOnline(recipient)) {
            SocialUser senderUser = userCopyService.load(List.of(sender)).get(sender);
            pushService.sendToUsers(List.of(recipient), userCopyService.displayNameOf(senderUser), previewOf(message),
                    Map.of("type", PUSH_TYPE_CHAT,
                            "referenceType", REFERENCE_CONVERSATION,
                            "referenceId", message.getConversationId().toString()));
        }
    }

    String previewOf(Message message) {
        return switch (message.getType()) {
            case TEXT -> TextUtils.preview(message.getContent(), PUSH_PREVIEW_LENGTH);
            case IMAGE -> messageSource.getMessage("social.chat.preview.image", null, pushLocale);
            case VOICE -> messageSource.getMessage("social.chat.preview.voice", null, pushLocale);
            case ROUTE -> messageSource.getMessage("social.chat.preview.route", null, pushLocale);
            case INVITE -> messageSource.getMessage("social.chat.preview.invite", null, pushLocale);
        };
    }

    /**
     * Ảnh/âm thanh phải nằm trong thư mục đã ký cho đúng cuộc trò chuyện và người gửi, trên đúng cloud của hệ thống:
     * không cho dùng link ảnh của cuộc trò chuyện khác hoặc của người khác.
     */
    void validateMedia(String conversationId, String me, SendMessageRequest request) {
        String resourceType = request.getType() == MessageType.IMAGE
                ? CloudinaryClient.RESOURCE_IMAGE : CloudinaryClient.RESOURCE_VIDEO;
        cloudinaryClient.validateAsset(request.getMediaUrl(), request.getMediaPublicId(),
                access.mediaFolder(conversationId, me), resourceType);
    }

    private CreationResult<MessageResponse> duplicateOf(Message existing, String conversationId) {
        // Cùng clientMessageId nhưng khác cuộc trò chuyện: app dùng lại ID sai, không trả tin của chỗ khác
        if (!existing.getConversationId().equals(conversationId)) {
            throw new AppException(SocialErrorCode.INVALID_MESSAGE_CONTENT, "clientMessageId");
        }
        return new CreationResult<>(SocialMapper.toMessage(existing), false);
    }

    private static boolean isMedia(MessageType type) {
        return type == MessageType.IMAGE || type == MessageType.VOICE;
    }
}
