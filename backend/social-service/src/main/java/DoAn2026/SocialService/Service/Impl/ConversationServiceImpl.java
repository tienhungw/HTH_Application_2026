package DoAn2026.SocialService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.SocialService.Dto.Realtime.ReadReceiptEvent;
import DoAn2026.SocialService.Dto.Request.OpenConversationRequest;
import DoAn2026.SocialService.Dto.Response.ConversationResponse;
import DoAn2026.SocialService.Dto.Response.UnreadCountResponse;
import DoAn2026.SocialService.Entity.Conversation;
import DoAn2026.SocialService.Entity.Friendship;
import DoAn2026.SocialService.Entity.Message;
import DoAn2026.SocialService.Entity.SocialUser;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import DoAn2026.SocialService.Mapper.SocialMapper;
import DoAn2026.SocialService.Repository.ConversationRepository;
import DoAn2026.SocialService.Repository.FriendshipRepository;
import DoAn2026.SocialService.Repository.MessageRepository;
import DoAn2026.SocialService.Service.ConversationService;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class ConversationServiceImpl implements ConversationService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final FriendshipRepository friendshipRepository;
    private final UserCopyService userCopyService;
    private final RealtimePublisher realtimePublisher;
    private final ConversationAccess access;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public ConversationServiceImpl(ConversationRepository conversationRepository,
                                   MessageRepository messageRepository,
                                   FriendshipRepository friendshipRepository,
                                   UserCopyService userCopyService,
                                   RealtimePublisher realtimePublisher,
                                   ConversationAccess access,
                                   Clock clock,
                                   PlatformTransactionManager transactionManager) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.friendshipRepository = friendshipRepository;
        this.userCopyService = userCopyService;
        this.realtimePublisher = realtimePublisher;
        this.access = access;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ConversationResponse> getConversations(int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        Page<Conversation> conversations = conversationRepository.findInbox(me, PageRequest.of(page, size));
        Map<String, ConversationResponse> responses = toResponses(conversations.getContent(), me);
        return PageResponse.from(conversations.map(c -> responses.get(c.getId())));
    }

    /**
     * Hai người cùng mở cuộc trò chuyện lần đầu: unique ux_conversations_pair chặn một bên;
     * bên đó đọc lại cuộc trò chuyện vừa được tạo trong transaction mới.
     */
    @Override
    public ConversationResponse openConversation(OpenConversationRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        String friend = request.getFriendUserId();
        if (me.equals(friend)) {
            throw new AppException(SocialErrorCode.CANNOT_TARGET_SELF);
        }
        if (!friendshipRepository.areFriends(me, friend)) {
            throw new AppException(SocialErrorCode.NOT_FRIENDS);
        }
        Conversation conversation;
        try {
            conversation = transaction.execute(status -> conversationRepository.findPair(me, friend)
                    .orElseGet(() -> conversationRepository.saveAndFlush(Conversation.between(me, friend))));
        } catch (DataIntegrityViolationException e) {
            conversation = transaction.execute(status -> conversationRepository.findPair(me, friend)
                    .orElseThrow(() -> e));
        }
        return toResponses(List.of(Objects.requireNonNull(conversation)), me).get(conversation.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public ConversationResponse getConversation(String conversationId) {
        String me = SecurityUtils.getCurrentUserId();
        Conversation conversation = access.loadMember(conversationId, me);
        return toResponses(List.of(conversation), me).get(conversationId);
    }

    /**
     * Mở nhiều thiết bị cùng lúc có thể gửi mốc cũ hơn: Conversation.markRead không lùi mốc,
     * không đổi thì không đẩy gì cho người kia.
     */
    @Override
    @Transactional
    public void markRead(String conversationId, long seq) {
        String me = SecurityUtils.getCurrentUserId();
        Conversation conversation = access.loadMemberForUpdate(conversationId, me);
        if (!conversation.markRead(me, seq)) {
            return;
        }
        ReadReceiptEvent event = ReadReceiptEvent.builder()
                .conversationId(conversationId)
                .readerId(me)
                .readSeq(conversation.readSeqOf(me))
                .readAt(TimeUtils.now(clock))
                .build();
        realtimePublisher.sendAfterCommit(conversation.otherParticipant(me), RealtimePublisher.READ_RECEIPTS, event);
    }

    @Override
    @Transactional(readOnly = true)
    public UnreadCountResponse getUnreadCount() {
        String me = SecurityUtils.getCurrentUserId();
        return UnreadCountResponse.builder()
                .conversationsWithUnread(conversationRepository.countWithUnread(me))
                .totalUnreadMessages(conversationRepository.sumUnreadMessages(me))
                .build();
    }

    private Map<String, ConversationResponse> toResponses(List<Conversation> conversations, String me) {
        List<String> others = conversations.stream().map(c -> c.otherParticipant(me)).distinct().toList();
        Map<String, SocialUser> users = userCopyService.load(others);
        Set<String> friends = new HashSet<>();
        if (!others.isEmpty()) {
            friendshipRepository.findAllBetween(me, others).stream()
                    .filter(Friendship::isAccepted)
                    .forEach(f -> friends.add(f.otherUserOf(me)));
        }
        Map<String, Message> lastMessages = new HashMap<>();
        List<String> lastIds = conversations.stream().map(Conversation::getLastMessageId).filter(Objects::nonNull).toList();
        if (!lastIds.isEmpty()) {
            messageRepository.findAllById(lastIds).forEach(m -> lastMessages.put(m.getId(), m));
        }

        Map<String, ConversationResponse> result = new HashMap<>();
        for (Conversation c : conversations) {
            String other = c.otherParticipant(me);
            SocialUser otherUser = users.get(other);
            result.put(c.getId(), ConversationResponse.builder()
                    .id(c.getId())
                    .otherUser(userCopyService.summaryOf(other, otherUser))
                    .canSend(friends.contains(other) && otherUser != null && otherUser.isActive())
                    // Tin cuối đã thu hồi vẫn trả về với recalled = true: app hiển thị "Tin nhắn đã được thu hồi"
                    .lastMessage(c.getLastMessageId() == null ? null : SocialMapper.toMessage(lastMessages.get(c.getLastMessageId())))
                    .unreadCount(c.unreadCountOf(me))
                    .otherReadSeq(c.readSeqOf(other))
                    .lastMessageAt(c.getLastMessageAt())
                    .build());
        }
        return result;
    }
}
