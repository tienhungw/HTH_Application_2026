package DoAn2026.UserService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.UserService.Dto.Request.EmergencyContactRequest;
import DoAn2026.UserService.Dto.Response.EmergencyContactResponse;
import DoAn2026.UserService.Service.EmergencyContactService;
import DoAn2026.Common.Utils.MessageTranslator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(ApiConstants.API_BASE + "/users/me/emergency-contacts")
@RequiredArgsConstructor
@Tag(name = "Liên hệ khẩn cấp", description = "Tối đa 5 liên hệ, luôn có đúng một liên hệ mặc định "
        + "(người được báo đầu tiên khi có SOS). Yêu cầu đã hoàn thành onboarding.")
public class EmergencyContactController {

    private final EmergencyContactService contactService;
    private final MessageTranslator translator;

    @GetMapping
    @Operation(summary = "Danh sách liên hệ khẩn cấp", description = "Liên hệ mặc định đứng đầu.")
    public ApiResponse<List<EmergencyContactResponse>> list() {
        return ApiResponse.success(contactService.getMyContacts(), translator.get("user.contact.list.success"));
    }

    @PostMapping
    @Operation(summary = "Thêm liên hệ khẩn cấp",
            description = "Số điện thoại không được trùng liên hệ khác và không được là số của chính bạn. "
                    + "isDefault=true thì liên hệ này thành mặc định.")
    public ResponseEntity<ApiResponse<EmergencyContactResponse>> create(@Valid @RequestBody EmergencyContactRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(contactService.createContact(request), translator.get("user.contact.create.success")));
    }

    @PutMapping("/{contactId}")
    @Operation(summary = "Sửa liên hệ khẩn cấp",
            description = "isDefault=true thì liên hệ này thành mặc định. Gửi isDefault=false cho liên hệ đang mặc định "
                    + "sẽ bị bỏ qua: muốn đổi mặc định hãy đặt một liên hệ khác làm mặc định.")
    public ApiResponse<EmergencyContactResponse> update(@PathVariable @Positive(message = "{validation.id.positive}") Long contactId,
                                                        @Valid @RequestBody EmergencyContactRequest request) {
        return ApiResponse.success(contactService.updateContact(contactId, request), translator.get("user.contact.update.success"));
    }

    @DeleteMapping("/{contactId}")
    @Operation(summary = "Xóa liên hệ khẩn cấp",
            description = "Không xóa được liên hệ cuối cùng hoặc liên hệ đang mặc định.")
    public ApiResponse<Void> delete(@PathVariable @Positive(message = "{validation.id.positive}") Long contactId) {
        contactService.deleteContact(contactId);
        return ApiResponse.success(null, translator.get("user.contact.delete.success"));
    }

    @PatchMapping("/{contactId}/default")
    @Operation(summary = "Đặt làm liên hệ mặc định", description = "Trả về danh sách liên hệ sau khi đổi.")
    public ApiResponse<List<EmergencyContactResponse>> setDefault(@PathVariable @Positive(message = "{validation.id.positive}") Long contactId) {
        return ApiResponse.success(contactService.setDefaultContact(contactId), translator.get("user.contact.default.success"));
    }
}
