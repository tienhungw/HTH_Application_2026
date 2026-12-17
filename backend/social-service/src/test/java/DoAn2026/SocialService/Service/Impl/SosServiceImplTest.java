package DoAn2026.SocialService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.Payload.RunningPayloads.SosTriggeredPayload;
import DoAn2026.Common.Event.ProcessedEventRepository;
import DoAn2026.SocialService.Client.SmsSender.SmsResult;
import DoAn2026.SocialService.Client.SmsSender;
import DoAn2026.SocialService.Client.UserServiceClient.EmergencyContactInfo;
import DoAn2026.SocialService.Client.UserServiceClient;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.PushProperties;
import DoAn2026.SocialService.Entity.SosAlert;
import DoAn2026.SocialService.Entity.SosDelivery;
import DoAn2026.SocialService.Enums.NotificationType;
import DoAn2026.SocialService.Enums.SosAlertStatus;
import DoAn2026.SocialService.Enums.SosChannel;
import DoAn2026.SocialService.Enums.SosDeliveryStatus;
import DoAn2026.SocialService.Repository.FriendshipRepository;
import DoAn2026.SocialService.Repository.SosAlertRepository;
import DoAn2026.SocialService.Repository.SosDeliveryRepository;
import DoAn2026.SocialService.Service.NotificationService;
import DoAn2026.SocialService.Service.UserCopyService;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.client.ResourceAccessException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@SuppressWarnings("unchecked")
class SosServiceImplTest {

    private static final String USER = "aaaaaaaa-0000-0000-0000-000000000001";
    private static final String FRIEND = "bbbbbbbb-0000-0000-0000-000000000002";
    private static final String SOS_ID = "dddddddd-0000-0000-0000-000000000004";
    private static final LocalDateTime NOW = TimeUtils.parse("2026-10-30T04:05:00Z");
    private static final String PHONE = "+84912345678";

    @Mock
    private SosAlertRepository alertRepository;
    @Mock
    private SosDeliveryRepository deliveryRepository;
    @Mock
    private ProcessedEventRepository processedEventRepository;
    @Mock
    private FriendshipRepository friendshipRepository;
    @Mock
    private UserCopyService userCopyService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private UserServiceClient userServiceClient;
    @Mock
    private SmsSender smsSender;
    @Mock
    private MessageSource messageSource;
    @Mock
    private PlatformTransactionManager transactionManager;

    private SosServiceImpl service;
    // Bản ghi "trong database" do repository giả lưu lại
    private SosAlert storedAlert;
    private final List<SosDelivery> deliveries = new ArrayList<>();

    @BeforeEach
    void setUp() {
        service = new SosServiceImpl(alertRepository, deliveryRepository, processedEventRepository, friendshipRepository,
                userCopyService, notificationService, userServiceClient, smsSender, messageSource,
                new ObjectMapper().findAndRegisterModules(), new PushProperties(), Clock.fixed(TimeUtils.toInstant(NOW), ZoneOffset.UTC),
                transactionManager);
        when(alertRepository.save(any())).thenAnswer(inv -> storedAlert = inv.getArgument(0));
        when(alertRepository.findById(SOS_ID)).thenAnswer(inv -> Optional.ofNullable(storedAlert));
        when(alertRepository.getReferenceById(SOS_ID)).thenAnswer(inv -> storedAlert);
        when(deliveryRepository.save(any())).thenAnswer(inv -> {
            SosDelivery delivery = inv.getArgument(0);
            deliveries.add(delivery);
            return delivery;
        });
        when(userCopyService.load(any())).thenReturn(Map.of());
        when(userCopyService.displayNameOf(any())).thenReturn("Nguyễn Lan");
        when(messageSource.getMessage(anyString(), any(), any())).thenReturn("chưa xác định được vị trí");
        when(userServiceClient.findDefaultEmergencyContact(USER))
                .thenReturn(Optional.of(new EmergencyContactInfo("Mẹ", PHONE)));
        when(smsSender.send(anyString(), anyString())).thenReturn(new SmsResult(true, "sms-1", null));
        when(friendshipRepository.findFriendIds(USER)).thenReturn(List.of(FRIEND));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void triggered_withContactAndFriend_sendsSmsNotifiesAndIsSent() {
        service.handleTriggered(envelope("evt-1"));

        ArgumentCaptor<String> content = ArgumentCaptor.forClass(String.class);
        verify(smsSender).send(eq(PHONE), content.capture());
        assertThat(content.getValue()).startsWith("[VataS] Nguyen Lan can tro giup khan cap luc 11:05")
                .contains("https://maps.google.com/?q=21.028500,105.854200");

        ArgumentCaptor<Map<String, String>> params = ArgumentCaptor.forClass(Map.class);
        verify(notificationService).notify(eq(List.of(FRIEND)), eq(NotificationType.FRIEND_SOS), eq(USER), eq("SOS"),
                eq(SOS_ID.toString()), params.capture(), eq("evt-1"));
        assertThat(params.getValue()).containsEntry("actorName", "Nguyễn Lan").containsEntry("time", "11:05")
                .containsEntry("mapUrl", "https://maps.google.com/?q=21.028500,105.854200");

        assertThat(deliveries).extracting(SosDelivery::getChannel).containsExactly(SosChannel.SMS, SosChannel.PUSH);
        assertThat(deliveries.get(0).getRecipient()).isEqualTo("0912***678");
        assertThat(deliveries.get(0).getStatus()).isEqualTo(SosDeliveryStatus.SENT);
        assertThat(deliveries.get(1).getRecipient()).isEqualTo(FRIEND.toString());
        assertThat(storedAlert.getStatus()).isEqualTo(SosAlertStatus.SENT);
    }

    @Test
    void triggered_redelivered_doesNotSendSmsAgain() {
        when(alertRepository.existsById(SOS_ID)).thenReturn(true);

        service.handleTriggered(envelope("evt-1"));

        verify(smsSender, never()).send(anyString(), anyString());
        verify(notificationService, never()).notify(any(), any(), any(), any(), any(), any(), any());
        verify(alertRepository, never()).save(any());
    }

    @Test
    void triggered_userServiceDown_stillNotifiesFriendsAndIsPartial() {
        when(userServiceClient.findDefaultEmergencyContact(USER)).thenThrow(new ResourceAccessException("timeout"));

        service.handleTriggered(envelope("evt-1"));

        verify(smsSender, never()).send(anyString(), anyString());
        verify(notificationService).notify(eq(List.of(FRIEND)), eq(NotificationType.FRIEND_SOS), eq(USER), any(), any(),
                any(), eq("evt-1"));
        SosDelivery sms = deliveries.get(0);
        assertThat(sms.getStatus()).isEqualTo(SosDeliveryStatus.FAILED);
        assertThat(sms.getRecipient()).isEqualTo(SosServiceImpl.UNKNOWN_RECIPIENT);
        assertThat(sms.getErrorMessage()).isEqualTo(SosServiceImpl.CONTACT_LOOKUP_FAILED);
        assertThat(storedAlert.getStatus()).isEqualTo(SosAlertStatus.PARTIAL);
    }

    @Test
    void triggered_noFriendsButSmsSent_isPartialWithoutPushRows() {
        when(friendshipRepository.findFriendIds(USER)).thenReturn(List.of());

        service.handleTriggered(envelope("evt-1"));

        verify(notificationService, never()).notify(any(), any(), any(), any(), any(), any(), any());
        assertThat(deliveries).extracting(SosDelivery::getChannel).containsExactly(SosChannel.SMS);
        assertThat(storedAlert.getStatus()).isEqualTo(SosAlertStatus.PARTIAL);
    }

    @Test
    void triggered_noContactNoFriends_isFailedWithSkippedSms() {
        when(userServiceClient.findDefaultEmergencyContact(USER)).thenReturn(Optional.empty());
        when(friendshipRepository.findFriendIds(USER)).thenReturn(List.of());

        service.handleTriggered(envelope("evt-1"));

        assertThat(deliveries).hasSize(1);
        assertThat(deliveries.get(0).getStatus()).isEqualTo(SosDeliveryStatus.SKIPPED);
        assertThat(storedAlert.getStatus()).isEqualTo(SosAlertStatus.FAILED);
    }

    @Test
    void outcome_coversAllThreeStates() {
        assertThat(SosServiceImpl.outcome(true, 2)).isEqualTo(SosAlertStatus.SENT);
        assertThat(SosServiceImpl.outcome(true, 0)).isEqualTo(SosAlertStatus.PARTIAL);
        assertThat(SosServiceImpl.outcome(false, 1)).isEqualTo(SosAlertStatus.PARTIAL);
        assertThat(SosServiceImpl.outcome(false, 0)).isEqualTo(SosAlertStatus.FAILED);
    }

    @Test
    void resolve_afterSmsWasSent_sendsSafeSmsAndNotifiesFriends() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(USER, null, List.of()));
        storedAlert = SosAlert.builder().id(SOS_ID).userId(USER).status(SosAlertStatus.SENT).triggeredAt(NOW).build();
        when(alertRepository.findByIdAndUserIdForUpdate(SOS_ID, USER)).thenReturn(Optional.of(storedAlert));
        when(deliveryRepository.existsByAlertIdAndChannelAndStatusAndFollowUpFalse(SOS_ID, SosChannel.SMS,
                SosDeliveryStatus.SENT)).thenReturn(true);
        when(deliveryRepository.findByAlertIdInOrderByIdAsc(any())).thenReturn(List.of());

        service.resolve(SOS_ID);

        assertThat(storedAlert.getStatus()).isEqualTo(SosAlertStatus.RESOLVED);
        assertThat(storedAlert.getResolvedAt()).isEqualTo(NOW);
        verify(smsSender, times(1)).send(PHONE, "[VataS] Nguyen Lan da an toan luc 11:05.");
        assertThat(deliveries).singleElement().satisfies(d -> assertThat(d.isFollowUp()).isTrue());
        verify(notificationService).notify(eq(List.of(FRIEND)), eq(NotificationType.FRIEND_SOS_RESOLVED), eq(USER),
                eq("SOS"), eq(SOS_ID.toString()), any(), eq("sos-resolved:" + SOS_ID));
    }

    @Test
    void resolve_whenSmsNeverSent_sendsNoSafeSms() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(USER, null, List.of()));
        storedAlert = SosAlert.builder().id(SOS_ID).userId(USER).status(SosAlertStatus.PARTIAL).triggeredAt(NOW).build();
        when(alertRepository.findByIdAndUserIdForUpdate(SOS_ID, USER)).thenReturn(Optional.of(storedAlert));
        when(deliveryRepository.findByAlertIdInOrderByIdAsc(any())).thenReturn(List.of());

        service.resolve(SOS_ID);

        verify(smsSender, never()).send(anyString(), anyString());
        verify(userServiceClient, never()).findDefaultEmergencyContact(any());
    }

    private static EventEnvelope<Object> envelope(String eventId) {
        return EventEnvelope.builder().eventId(eventId).payload(SosTriggeredPayload.builder()
                .sosId(SOS_ID).userId(USER).latitude(21.0285).longitude(105.8542).triggeredAt(NOW).build()).build();
    }
}
