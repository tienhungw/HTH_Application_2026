package DoAn2026.UserService.Service.Impl;

import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Utils.ContactUtils;
import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.UserService.Configuration.UserProperties.EmergencyContactProperties;
import DoAn2026.UserService.Dto.Request.EmergencyContactRequest;
import DoAn2026.UserService.Dto.Response.EmergencyContactResponse;
import DoAn2026.UserService.Entity.EmergencyContact;
import DoAn2026.UserService.Entity.UserProfile;
import DoAn2026.UserService.Exception.UserErrorCode;
import DoAn2026.UserService.Mapper.UserMapper;
import DoAn2026.UserService.Repository.EmergencyContactRepository;
import DoAn2026.UserService.Service.EmergencyContactService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Sau onboarding mỗi người luôn có 1-5 liên hệ và đúng một liên hệ mặc định
 * (người được báo đầu tiên khi có SOS / cảnh báo sức khỏe).
 */
@Service
@RequiredArgsConstructor
public class EmergencyContactServiceImpl implements EmergencyContactService {

    private final ProfileLoader profileLoader;
    private final EmergencyContactRepository contactRepository;
    private final EmergencyContactProperties properties;

    @Override
    @Transactional(readOnly = true)
    public List<EmergencyContactResponse> getMyContacts() {
        UserProfile profile = profileLoader.loadMineOnboarded();
        return listContacts(profile.getUserId());
    }

    @Override
    @Transactional
    public EmergencyContactResponse createContact(EmergencyContactRequest request) {
        UserProfile profile = profileLoader.loadMineOnboarded();
        String userId = profile.getUserId();
        if (contactRepository.countByUserProfileUserId(userId) >= properties.getMax()) {
            throw new AppException(UserErrorCode.EMERGENCY_CONTACT_LIMIT_EXCEEDED, properties.getMax());
        }
        String phone = normalizeContactPhone(profile, request.getPhoneNumber());
        if (contactRepository.existsByUserProfileUserIdAndPhoneNumber(userId, phone)) {
            throw new AppException(UserErrorCode.EMERGENCY_CONTACT_DUPLICATE_PHONE);
        }

        EmergencyContact contact = EmergencyContact.builder()
                .userProfile(profile)
                .contactName(request.getContactName().trim())
                .phoneNumber(phone)
                .relationship(TextUtils.trimToNull(request.getRelationship()))
                .isDefault(false)
                .build();
        // Phòng dữ liệu cũ chưa có liên hệ mặc định: liên hệ mới tự thành mặc định
        boolean noDefaultYet = contactRepository.findByUserProfileUserIdAndIsDefaultTrue(userId).isEmpty();
        if (Boolean.TRUE.equals(request.getIsDefault()) || noDefaultYet) {
            makeDefault(userId, contact);
        }
        return UserMapper.toContact(contactRepository.saveAndFlush(contact));
    }

    @Override
    @Transactional
    public EmergencyContactResponse updateContact(Long contactId, EmergencyContactRequest request) {
        UserProfile profile = profileLoader.loadMineOnboarded();
        String userId = profile.getUserId();
        EmergencyContact contact = findOwnContact(contactId, userId);

        String phone = normalizeContactPhone(profile, request.getPhoneNumber());
        if (contactRepository.existsByUserProfileUserIdAndPhoneNumberAndIdNot(userId, phone, contactId)) {
            throw new AppException(UserErrorCode.EMERGENCY_CONTACT_DUPLICATE_PHONE);
        }
        contact.setContactName(request.getContactName().trim());
        contact.setPhoneNumber(phone);
        contact.setRelationship(TextUtils.trimToNull(request.getRelationship()));

        // isDefault=false trên liên hệ đang mặc định bị bỏ qua: không cho bỏ mặc định mà không chọn liên hệ khác
        if (Boolean.TRUE.equals(request.getIsDefault()) && !contact.isDefault()) {
            makeDefault(userId, contact);
        }
        contactRepository.flush();
        return UserMapper.toContact(contact);
    }

    @Override
    @Transactional
    public void deleteContact(Long contactId) {
        UserProfile profile = profileLoader.loadMineOnboarded();
        String userId = profile.getUserId();
        EmergencyContact contact = findOwnContact(contactId, userId);

        if (contactRepository.countByUserProfileUserId(userId) <= 1) {
            throw new AppException(UserErrorCode.CANNOT_DELETE_LAST_CONTACT);
        }
        if (contact.isDefault()) {
            throw new AppException(UserErrorCode.CANNOT_DELETE_DEFAULT_CONTACT);
        }
        contactRepository.delete(contact);
    }

    @Override
    @Transactional
    public List<EmergencyContactResponse> setDefaultContact(Long contactId) {
        UserProfile profile = profileLoader.loadMineOnboarded();
        String userId = profile.getUserId();
        EmergencyContact contact = findOwnContact(contactId, userId);
        if (!contact.isDefault()) {
            makeDefault(userId, contact);
            contactRepository.flush();
        }
        return listContacts(userId);
    }

    /**
     * Unique index ux_contacts_one_default được PostgreSQL kiểm tra sau từng câu lệnh, nên phải
     * bỏ mặc định cũ (UPDATE + flush) trước rồi mới đặt mặc định mới, trong cùng transaction.
     */
    private void makeDefault(String userId, EmergencyContact target) {
        Optional<EmergencyContact> current = contactRepository.findByUserProfileUserIdAndIsDefaultTrue(userId);
        contactRepository.clearDefault(userId);
        // Đồng bộ đối tượng đang nằm trong persistence context với database (UPDATE hàng loạt không cập nhật chúng)
        current.ifPresent(c -> c.setDefault(false));
        contactRepository.flush();
        target.setDefault(true);
    }

    private EmergencyContact findOwnContact(Long contactId, String userId) {
        return contactRepository.findByIdAndUserProfileUserId(contactId, userId)
                .orElseThrow(() -> new AppException(UserErrorCode.EMERGENCY_CONTACT_NOT_FOUND));
    }

    private List<EmergencyContactResponse> listContacts(String userId) {
        return UserMapper.toContacts(contactRepository.findByUserProfileUserIdOrderByIsDefaultDescCreatedAtAsc(userId));
    }

    /**
     * Dùng chung với onboarding: chuẩn hóa số và chặn số của chính người dùng, vì khi người dùng
     * gặp sự cố, gọi vào chính điện thoại của họ là vô ích.
     */
    static String normalizeContactPhone(UserProfile owner, String rawPhone) {
        String phone = ContactUtils.normalizePhone(rawPhone.trim());
        if (phone.equals(owner.getPhoneNumber())) {
            throw new AppException(UserErrorCode.EMERGENCY_CONTACT_SAME_AS_OWN_PHONE);
        }
        return phone;
    }
}
