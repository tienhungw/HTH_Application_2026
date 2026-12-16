package DoAn2026.UserService.Service;

import DoAn2026.UserService.Dto.Request.EmergencyContactRequest;
import DoAn2026.UserService.Dto.Response.EmergencyContactResponse;

import java.util.List;

public interface EmergencyContactService {

    List<EmergencyContactResponse> getMyContacts();

    EmergencyContactResponse createContact(EmergencyContactRequest request);

    EmergencyContactResponse updateContact(Long contactId, EmergencyContactRequest request);

    void deleteContact(Long contactId);

    List<EmergencyContactResponse> setDefaultContact(Long contactId);
}
