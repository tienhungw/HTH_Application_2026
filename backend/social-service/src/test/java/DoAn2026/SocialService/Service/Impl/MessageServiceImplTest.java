package DoAn2026.SocialService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Dto.CursorPageResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Media.CloudinaryClient;
import DoAn2026.SocialService.Client.RunSummaryClient;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.CloudinaryProperties;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.PushProperties;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.SocialProperties;
import DoAn2026.SocialService.Dto.Realtime.RealtimeMessageEvent;
import DoAn2026.SocialService.Dto.Request.SendMessageRequest;
import DoAn2026.SocialService.Dto.Response.CreationResult;
import DoAn2026.SocialService.Dto.Response.MessageResponse;
import DoAn2026.SocialService.Entity.Conversation;
import DoAn2026.SocialService.Entity.Message;
import DoAn2026.SocialService.Enums.MessageType;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import DoAn2026.SocialService.Repository.ConversationRepository;
import DoAn2026.SocialService.Repository.FriendshipRepository;
import DoAn2026.SocialService.Repository.MessageRepository;
import DoAn2026.SocialService.Service.PushService;
import DoAn2026.SocialService.Service.RealtimePublisher;
import DoAn2026.SocialService.Service.UserCopyService;
import com.cloudinary.Cloudinary;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.MessageSource;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MessageServiceImplTest {

    private static final String ME = "aaaaaaaa-0000-0000-0000-000000000001";
    private static final String OTHER = "bbbbbbbb-0000-0000-0000-000000000002";
    private static final LocalDateTime NOW = TimeUtils.parse("2026-10-30T04:00:00Z");

    @Mock
    private ConversationRepository conversationRepository;
    @Mock
    private MessageRepository messageRepository;
    @Mock
    private FriendshipRepository friendshipRepository;
    @Mock
    private UserCopyService userCopyService;
    @Mock
    private RealtimePublisher realtimePublisher;
    @Mock
    private PushService pushService;
    @Mock
    private RunSummaryClient runSummaryClient;
    @Mock
    private Cloudinary cloudinary;
    @Mock
    private MessageSource messageSource;
    @Mock
    private PlatformTransactionManager transactionManager;

    private CloudinaryClient cloudinaryClient;
    private MessageServiceImpl service;
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(ME, null, List.of()));
        CloudinaryProperties cloudinaryProperties = new CloudinaryProperties();
        cloudinaryProperties.setCloudName("demo");
        cloudinaryProperties.setApiKey("key");
        cloudinaryProperties.setApiSecret("secret");
        SocialProperties socialProperties = new SocialProperties();
        socialProperties.setRecallWindow(Duration.ofMinutes(15));
        ConversationAccess access = new ConversationAccess(conversationRepository, cloudinaryProperties);
        cloudinaryClient = spy(new CloudinaryClient(cloudinary, cloudinaryProperties, Clock.fixed(TimeUtils.toInstant(NOW), ZoneOffset.UTC),
                Runnable::run, SocialErrorCode.MEDIA_UPLOAD_UNAVAILABLE, SocialErrorCode.INVALID_MEDIA));
        doNothing().when(cloudinaryClient).delete(anyString(), anyString());
        service = new MessageServiceImpl(conversationRepository, messageRepository, friendshipRepository, userCopyService,
                realtimePublisher, pushService, runSummaryClient, cloudinaryClient, access,
                socialProperties, messageSource, new PushProperties(), Clock.fixed(TimeUtils.toInstant(NOW), ZoneOffset.UTC), transactionManager);
        conversation = Conversation.between(ME, OTHER);
        conversation.setId(UUID.randomUUID().toString());
        when(conversationRepository.findById(conversation.getId())).thenReturn(Optional.of(conversation));
        when(conversationRepository.findByIdForUpdate(conversation.getId())).thenReturn(Optional.of(conversation));
        when(friendshipRepository.areFriends(ME, OTHER)).thenReturn(true);
        when(messageRepository.save(any())).thenAnswer(inv -> {
            Message m = inv.getArgument(0);
            m.setId(UUID.randomUUID().toString());
            return m;
        });
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ---------- Xem và gửi tin (chuyển từ ChatServiceImplTest) ----------

    @Test
    void messages_cursorPage_isAscendingWithNextCursor() {
        // Repository trả limit + 1 tin, mới nhất trước
        List<Message> newestFirst = new ArrayList<>();
        for (long seq = 10; seq >= 7; seq--) {
            newestFirst.add(message(seq, ME));
        }
        when(messageRepository.findByConversationIdAndSeqLessThanOrderBySeqDesc(eq(conversation.getId()), eq(11L),
                any(Pageable.class))).thenReturn(newestFirst);

        CursorPageResponse<MessageResponse> page = service.getMessages(conversation.getId(), 11L, 3);

        assertThat(page.getItems()).extracting(MessageResponse::getSeq).containsExactly(8L, 9L, 10L);
        assertThat(page.isHasMore()).isTrue();
        assertThat(page.getNextCursor()).isEqualTo(8L);
    }

    @Test
    void messages_lastPage_hasNoCursor() {
        when(messageRepository.findByConversationIdAndSeqLessThanOrderBySeqDesc(eq(conversation.getId()), anyLong(),
                any(Pageable.class))).thenReturn(List.of(message(2, ME), message(1, ME)));

        CursorPageResponse<MessageResponse> page = service.getMessages(conversation.getId(), null, 30);

        assertThat(page.getItems()).extracting(MessageResponse::getSeq).containsExactly(1L, 2L);
        assertThat(page.isHasMore()).isFalse();
        assertThat(page.getNextCursor()).isNull();
    }

    @Test
    void messages_ofOtherPeoplesConversation_isNotFound() {
        Conversation foreign = Conversation.between(OTHER, UUID.randomUUID().toString());
        foreign.setId(UUID.randomUUID().toString());
        when(conversationRepository.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        assertErrorCode(() -> service.getMessages(foreign.getId(), null, 30), SocialErrorCode.CONVERSATION_NOT_FOUND);
    }

    @Test
    void send_text_assignsNextSeqAndMarksSenderRead() {
        CreationResult<MessageResponse> result = service.sendMessage(conversation.getId(), text("  Xin chào  "));

        assertThat(result.isCreated()).isTrue();
        assertThat(result.getBody().getSeq()).isEqualTo(1);
        assertThat(result.getBody().getContent()).isEqualTo("Xin chào");
        assertThat(conversation.getLastSeq()).isEqualTo(1);
        assertThat(conversation.readSeqOf(ME)).isEqualTo(1);
        assertThat(conversation.unreadCountOf(OTHER)).isEqualTo(1);
        assertThat(conversation.getLastMessageAt()).isEqualTo(NOW);
    }

    @Test
    void send_sameClientMessageIdAgain_returnsExistingWithoutNewSeq() {
        SendMessageRequest request = text("hi");
        Message existing = message(5, ME);
        existing.setClientMessageId(request.getClientMessageId());
        when(messageRepository.findBySenderIdAndClientMessageId(ME, request.getClientMessageId()))
                .thenReturn(Optional.of(existing));

        CreationResult<MessageResponse> result = service.sendMessage(conversation.getId(), request);

        assertThat(result.isCreated()).isFalse();
        assertThat(result.getBody().getSeq()).isEqualTo(5);
        verify(messageRepository, never()).save(any());
    }

    @Test
    void send_afterUnfriend_isRejected() {
        when(friendshipRepository.areFriends(ME, OTHER)).thenReturn(false);

        assertErrorCode(() -> service.sendMessage(conversation.getId(), text("hi")), SocialErrorCode.NOT_FRIENDS);
    }

    @Test
    void send_imageFromAnotherFolder_isInvalidMedia() {
        String foreignId = "doan2026/chat/" + UUID.randomUUID().toString() + "/" + ME + "/a";
        SendMessageRequest request = SendMessageRequest.builder()
                .clientMessageId(UUID.randomUUID().toString())
                .type(MessageType.IMAGE)
                .mediaPublicId(foreignId)
                .mediaUrl("https://res.cloudinary.com/demo/image/upload/v1/" + foreignId + ".jpg")
                .build();

        assertErrorCode(() -> service.sendMessage(conversation.getId(), request), SocialErrorCode.INVALID_MEDIA);
    }

    @Test
    void send_imageInOwnFolder_passesMediaCheck() {
        String publicId = "doan2026/chat/" + conversation.getId() + "/" + ME + "/a";
        SendMessageRequest request = SendMessageRequest.builder()
                .clientMessageId(UUID.randomUUID().toString())
                .type(MessageType.IMAGE)
                .mediaPublicId(publicId)
                .mediaUrl("https://res.cloudinary.com/demo/image/upload/v1/" + publicId + ".jpg")
                .build();

        assertThat(service.sendMessage(conversation.getId(), request).getBody().getMediaUrl()).contains(publicId);
    }

    // ---------- Thu hồi ----------

    @Test
    void recall_withinWindow_clearsContentAndNotifiesBoth() {
        Message message = stored(message(3, ME), NOW.minus(Duration.ofMinutes(14)));

        MessageResponse response = service.recallMessage(message.getId());

        assertThat(response.isRecalled()).isTrue();
        assertThat(response.getContent()).isNull();
        assertThat(message.getRecalledAt()).isEqualTo(NOW);
        ArgumentCaptor<RealtimeMessageEvent> event = ArgumentCaptor.forClass(RealtimeMessageEvent.class);
        verify(realtimePublisher).send(eq(ME), eq(RealtimePublisher.MESSAGES), event.capture());
        verify(realtimePublisher).send(eq(OTHER), eq(RealtimePublisher.MESSAGES), any());
        assertThat(event.getValue().getEventType()).isEqualTo(MessageServiceImpl.EVENT_MESSAGE_RECALLED);
        verify(cloudinaryClient, never()).delete(anyString(), anyString());
    }

    @Test
    void recall_afterWindow_isExpiredWithMinutes() {
        Message message = stored(message(3, ME), NOW.minus(Duration.ofMinutes(16)));

        assertThatThrownBy(() -> service.recallMessage(message.getId()))
                .isInstanceOfSatisfying(AppException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(SocialErrorCode.MESSAGE_RECALL_EXPIRED);
                    assertThat(ex.getArgs()).containsExactly(15L);
                });
        assertThat(message.isRecalled()).isFalse();
    }

    @Test
    void recall_messageOfTheOtherPerson_isNotAllowed() {
        Message message = stored(message(3, OTHER), NOW);

        assertErrorCode(() -> service.recallMessage(message.getId()), SocialErrorCode.MESSAGE_RECALL_NOT_ALLOWED);
    }

    @Test
    void recall_inConversationIAmNotIn_isNotFound() {
        Conversation foreign = Conversation.between(OTHER, UUID.randomUUID().toString());
        foreign.setId(UUID.randomUUID().toString());
        when(conversationRepository.findById(foreign.getId())).thenReturn(Optional.of(foreign));
        Message message = message(1, OTHER);
        message.setConversationId(foreign.getId());
        stored(message, NOW);

        assertErrorCode(() -> service.recallMessage(message.getId()), SocialErrorCode.MESSAGE_NOT_FOUND);
    }

    @Test
    void recall_twice_isAlreadyRecalled() {
        Message message = stored(message(3, ME), NOW);
        message.recall(NOW);

        assertErrorCode(() -> service.recallMessage(message.getId()), SocialErrorCode.MESSAGE_ALREADY_RECALLED);
    }

    @Test
    void recall_image_deletesCloudinaryImage() {
        Message message = stored(media(MessageType.IMAGE, "doan2026/chat/c/u/photo"), NOW);

        service.recallMessage(message.getId());

        verify(cloudinaryClient).delete("doan2026/chat/c/u/photo", CloudinaryClient.RESOURCE_IMAGE);
        assertThat(message.getMediaPublicId()).isNull();
    }

    @Test
    void recall_voice_deletesAsVideoResource() {
        Message message = stored(media(MessageType.VOICE, "doan2026/chat/c/u/voice"), NOW);

        service.recallMessage(message.getId());

        verify(cloudinaryClient).delete("doan2026/chat/c/u/voice", CloudinaryClient.RESOURCE_VIDEO);
    }

    private Message stored(Message message, LocalDateTime createdAt) {
        message.setCreatedAt(createdAt);
        when(messageRepository.findByIdForUpdate(message.getId())).thenReturn(Optional.of(message));
        return message;
    }

    private SendMessageRequest text(String content) {
        return SendMessageRequest.builder().clientMessageId(UUID.randomUUID().toString()).type(MessageType.TEXT).content(content).build();
    }

    private Message media(MessageType type, String publicId) {
        Message message = message(4, ME);
        message.setType(type);
        message.setContent(null);
        message.setMediaPublicId(publicId);
        message.setMediaUrl("https://res.cloudinary.com/demo/x/upload/v1/" + publicId);
        return message;
    }

    private Message message(long seq, String sender) {
        return Message.builder()
                .id(UUID.randomUUID().toString())
                .conversationId(conversation.getId())
                .seq(seq)
                .senderId(sender)
                .clientMessageId(UUID.randomUUID().toString())
                .type(MessageType.TEXT)
                .content("m" + seq)
                .build();
    }

    private static void assertErrorCode(Runnable action, SocialErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(expected);
    }
}
