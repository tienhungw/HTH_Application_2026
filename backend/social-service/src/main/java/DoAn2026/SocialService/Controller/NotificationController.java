package DoAn2026.SocialService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.SocialService.Dto.Request.RegisterPushTokenRequest;
import DoAn2026.SocialService.Dto.Request.UnregisterPushTokenRequest;
import DoAn2026.SocialService.Dto.Response.MarkAllReadResponse;
import DoAn2026.SocialService.Dto.Response.NotificationResponse;
import DoAn2026.SocialService.Dto.Response.UnreadNotificationCountResponse;
import DoAn2026.SocialService.Service.NotificationService;
import DoAn2026.SocialService.Service.PushService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping(ApiConstants.API_BASE + "/notifications")
@RequiredArgsConstructor
@Tag(name = "Notification", description = "Thông báo trong app (icon chuông) và token push của điện thoại. "
        + "Thông báo mới đẩy qua WebSocket STOMP /user/queue/notifications.")
public class NotificationController {

    private final NotificationService notificationService;
    private final PushService pushService;
    private final MessageTranslator translator;

    @GetMapping
    @Operation(summary = "Danh sách thông báo", description = "Mới nhất trước. Tiêu đề và nội dung dịch theo Accept-Language.")
    public ApiResponse<PageResponse<NotificationResponse>> list(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(notificationService.getNotifications(unreadOnly, page, size),
                translator.get("social.notification.list.success"));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Số thông báo chưa đọc")
    public ApiResponse<UnreadNotificationCountResponse> unreadCount() {
        return ApiResponse.success(notificationService.getUnreadCount(),
                translator.get("social.notification.unread_count.success"));
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Đánh dấu một thông báo đã đọc", description = "Đã đọc rồi thì giữ nguyên.")
    public ApiResponse<NotificationResponse> markRead(@PathVariable @Positive(message = "{validation.id.positive}") Long id) {
        return ApiResponse.success(notificationService.markRead(id), translator.get("social.notification.read.success"));
    }

    @PatchMapping("/read-all")
    @Operation(summary = "Đánh dấu tất cả đã đọc")
    public ApiResponse<MarkAllReadResponse> markAllRead() {
        return ApiResponse.success(notificationService.markAllRead(), translator.get("social.notification.read_all.success"));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Xóa một thông báo")
    public ApiResponse<Void> delete(@PathVariable @Positive(message = "{validation.id.positive}") Long id) {
        notificationService.delete(id);
        return ApiResponse.success(null, translator.get("social.notification.deleted.success"));
    }

    @PostMapping("/push-tokens")
    @Operation(summary = "Đăng ký token push",
            description = "Gọi sau khi đăng nhập. Token đã thuộc tài khoản khác thì chuyển sang tài khoản hiện tại.")
    public ApiResponse<Void> registerPushToken(@Valid @RequestBody RegisterPushTokenRequest request) {
        pushService.register(request);
        return ApiResponse.success(null, translator.get("social.push_token.registered.success"));
    }

    @DeleteMapping("/push-tokens")
    @Operation(summary = "Hủy token push", description = "Gọi trước khi đăng xuất. Token không có vẫn trả thành công.")
    public ApiResponse<Void> unregisterPushToken(@Valid @RequestBody UnregisterPushTokenRequest request) {
        pushService.unregister(request);
        return ApiResponse.success(null, translator.get("social.push_token.unregistered.success"));
    }
}
