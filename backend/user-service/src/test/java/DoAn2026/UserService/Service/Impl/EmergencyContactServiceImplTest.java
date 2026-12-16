package DoAn2026.UserService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.UserService.Configuration.UserProperties.EmergencyContactProperties;
import DoAn2026.UserService.Dto.Request.EmergencyContactRequest;
import DoAn2026.UserService.Dto.Response.EmergencyContactResponse;
import DoAn2026.UserService.Entity.EmergencyContact;
import DoAn2026.UserService.Entity.UserProfile;
import DoAn2026.UserService.Enums.Language;
import DoAn2026.UserService.Exception.UserErrorCode;
import DoAn2026.UserService.Repository.EmergencyContactRepository;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmergencyContactServiceImplTest {

    private static final AtomicLong NEXT_ID = new AtomicLong();

    private static final String USER_ID = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";

    @Mock
    private ProfileLoader profileLoader;
    @Mock
    private EmergencyContactRepository contactRepository;

    private EmergencyContactServiceImpl contactService;
    private UserProfile profile;

    @BeforeEach
    void setUp() {
        contactService = new EmergencyContactServiceImpl(profileLoader, contactRepository, new EmergencyContactProperties());
        profile = UserProfile.builder()
                .userId(USER_ID)
                .displayName("Runner")
                .email("runner@gmail.com")
                .phoneNumber("+84912345678")
                .accountStatus(AccountStatus.ACTIVE)
                .language(Language.VI)
                .onboardingCompletedAt(TimeUtils.now())
                .build();
        when(profileLoader.loadMineOnboarded()).thenReturn(profile);
    }

    @Test
    void create_whenAlreadyFiveContacts_isRejected() {
        when(contactRepository.countByUserProfileUserId(USER_ID)).thenReturn(5L);

        assertThatThrownBy(() -> contactService.createContact(EmergencyContactRequest.builder()
                .contactName("Bạn thân").phoneNumber("0987654321").build()))
                .isInstanceOfSatisfying(AppException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(UserErrorCode.EMERGENCY_CONTACT_LIMIT_EXCEEDED);
                    assertThat(ex.getArgs()).containsExactly(5);
                });
        verify(contactRepository, never()).saveAndFlush(any());
    }

    @Test
    void delete_lastContact_isRejected() {
        EmergencyContact only = contact(true);
        when(contactRepository.findByIdAndUserProfileUserId(only.getId(), USER_ID)).thenReturn(Optional.of(only));
        when(contactRepository.countByUserProfileUserId(USER_ID)).thenReturn(1L);

        assertErrorCode(() -> contactService.deleteContact(only.getId()), UserErrorCode.CANNOT_DELETE_LAST_CONTACT);
        verify(contactRepository, never()).delete(any());
    }

    @Test
    void delete_defaultContact_isRejected() {
        EmergencyContact defaultContact = contact(true);
        when(contactRepository.findByIdAndUserProfileUserId(defaultContact.getId(), USER_ID)).thenReturn(Optional.of(defaultContact));
        when(contactRepository.countByUserProfileUserId(USER_ID)).thenReturn(3L);

        assertErrorCode(() -> contactService.deleteContact(defaultContact.getId()), UserErrorCode.CANNOT_DELETE_DEFAULT_CONTACT);
        verify(contactRepository, never()).delete(any());
    }

    @Test
    void setDefault_clearsOldDefaultAndFlushesBeforeSettingNewOne() {
        EmergencyContact oldDefault = contact(true);
        EmergencyContact target = contact(false);
        when(contactRepository.findByIdAndUserProfileUserId(target.getId(), USER_ID)).thenReturn(Optional.of(target));
        when(contactRepository.findByUserProfileUserIdAndIsDefaultTrue(USER_ID)).thenReturn(Optional.of(oldDefault));
        when(contactRepository.findByUserProfileUserIdOrderByIsDefaultDescCreatedAtAsc(USER_ID))
                .thenReturn(List.of(oldDefault, target));

        List<EmergencyContactResponse> result = contactService.setDefaultContact(target.getId());

        // Bỏ mặc định cũ và flush trước, tránh vi phạm unique index ux_contacts_one_default
        InOrder order = inOrder(contactRepository);
        order.verify(contactRepository).clearDefault(USER_ID);
        order.verify(contactRepository, atLeastOnce()).flush();
        assertThat(oldDefault.isDefault()).isFalse();
        assertThat(target.isDefault()).isTrue();
        // Liên hệ mặc định đứng đầu danh sách trả về
        assertThat(result.get(0).getId()).isEqualTo(target.getId());
        assertThat(result.get(0).isDefault()).isTrue();
    }

    @Test
    void setDefault_onCurrentDefault_doesNothing() {
        EmergencyContact current = contact(true);
        when(contactRepository.findByIdAndUserProfileUserId(current.getId(), USER_ID)).thenReturn(Optional.of(current));
        when(contactRepository.findByUserProfileUserIdOrderByIsDefaultDescCreatedAtAsc(USER_ID)).thenReturn(List.of(current));

        contactService.setDefaultContact(current.getId());

        verify(contactRepository, never()).clearDefault(any());
    }

    @Test
    void create_withOwnPhone_isRejected() {
        when(contactRepository.countByUserProfileUserId(USER_ID)).thenReturn(1L);

        assertErrorCode(() -> contactService.createContact(EmergencyContactRequest.builder()
                        .contactName("Tôi").phoneNumber("84912345678").build()),
                UserErrorCode.EMERGENCY_CONTACT_SAME_AS_OWN_PHONE);
    }

    // ID số tăng dần (đoán được): mọi thao tác theo id phải lọc theo người gọi. Liên hệ của người khác (id hợp lệ) thì
    // repository không tìm thấy với (id, userId của tôi) → cùng lỗi như id không tồn tại, không lộ dữ liệu.
    @Test
    void contactOfAnotherUser_isNotFoundForEveryOperation() {
        Long othersContactId = 4242L;
        when(contactRepository.findByIdAndUserProfileUserId(othersContactId, USER_ID)).thenReturn(Optional.empty());
        EmergencyContactRequest request = EmergencyContactRequest.builder()
                .contactName("Liên hệ").phoneNumber("0987654321").build();

        assertErrorCode(() -> contactService.updateContact(othersContactId, request), UserErrorCode.EMERGENCY_CONTACT_NOT_FOUND);
        assertErrorCode(() -> contactService.deleteContact(othersContactId), UserErrorCode.EMERGENCY_CONTACT_NOT_FOUND);
        assertErrorCode(() -> contactService.setDefaultContact(othersContactId), UserErrorCode.EMERGENCY_CONTACT_NOT_FOUND);
        verify(contactRepository, never()).delete(any());
        verify(contactRepository, never()).findById(any());
    }

    private EmergencyContact contact(boolean isDefault) {
        EmergencyContact contact = EmergencyContact.builder()
                .id(NEXT_ID.incrementAndGet())
                .userProfile(profile)
                .contactName("Liên hệ")
                .phoneNumber("+8498765432" + (isDefault ? "1" : "2"))
                .isDefault(isDefault)
                .build();
        contact.setCreatedAt(TimeUtils.now());
        return contact;
    }

    private static void assertErrorCode(Runnable action, UserErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(expected);
    }
}
