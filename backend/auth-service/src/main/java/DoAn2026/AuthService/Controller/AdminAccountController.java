package DoAn2026.AuthService.Controller;

import DoAn2026.AuthService.Dto.Request.AccountStatusChangeRequest;
import DoAn2026.AuthService.Dto.Response.AccountStatusLogResponse;
import DoAn2026.AuthService.Dto.Response.AdminAccountResponse;
import DoAn2026.AuthService.Dto.Response.LoginHistoryResponse;
import DoAn2026.AuthService.Enums.AccountStatusAction;
import DoAn2026.AuthService.Service.AdminAccountService;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Gateway đã chặn /api/v1/admin/** với người không phải ADMIN; @PreAuthorize là lớp bảo vệ thứ hai
 * phòng khi service bị gọi thẳng mà không qua Gateway.
 */
@RestController
@RequestMapping(ApiConstants.ADMIN_BASE + "/auth/accounts")
@RequiredArgsConstructor
@Tag(name = "Quản trị tài khoản", description = "Khóa, mở khóa và tra cứu tài khoản. Chỉ dành cho ADMIN.")
public class AdminAccountController {

    private final AdminAccountService adminAccountService;
    private final MessageTranslator translator;

    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{accountId}/status")
    @Operation(summary = "Khóa / mở khóa tài khoản",
            description = "action = LOCK: khóa, tài khoản bị đăng xuất khỏi mọi thiết bị; action = UNLOCK: mở khóa. "
                    + "Không áp dụng cho tài khoản quản trị. Thay cho PATCH .../lock và .../unlock.")
    public ApiResponse<AdminAccountResponse> changeStatus(@PathVariable @ValidId String accountId,
                                                          @Valid @RequestBody AccountStatusChangeRequest request) {
        String message = request.getAction() == AccountStatusAction.LOCK
                ? "auth.admin_lock.success" : "auth.admin_unlock.success";
        return ApiResponse.success(adminAccountService.changeStatus(accountId, request), translator.get(message));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{accountId}/status-history")
    @Operation(summary = "Lịch sử trạng thái", description = "Các lần chuyển trạng thái, mới nhất trước.")
    public ApiResponse<PageResponse<AccountStatusLogResponse>> statusHistory(
            @PathVariable @ValidId String accountId,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 100, message = "{validation.max}") int size) {
        return ApiResponse.success(adminAccountService.getStatusHistory(accountId, page, size),
                translator.get("auth.admin_status_history.success"));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{accountId}/logins")
    @Operation(summary = "Lịch sử đăng nhập",
            description = "20 lần mở phiên gần nhất (đăng nhập, xác thực đăng ký, đổi mật khẩu): sid, IP, User-Agent. "
                    + "current = phiên đang hiện hành của tài khoản một phiên.")
    public ApiResponse<List<LoginHistoryResponse>> loginHistory(@PathVariable @ValidId String accountId) {
        return ApiResponse.success(adminAccountService.getLoginHistory(accountId),
                translator.get("auth.admin_login_history.success"));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{accountId}")
    @Operation(summary = "Xem tài khoản", description = "Kèm thời điểm đăng nhập gần nhất và tình trạng tạm khóa đăng nhập.")
    public ApiResponse<AdminAccountResponse> getAccount(@PathVariable @ValidId String accountId) {
        return ApiResponse.success(adminAccountService.getAccount(accountId), translator.get("auth.admin_account_get.success"));
    }
}
