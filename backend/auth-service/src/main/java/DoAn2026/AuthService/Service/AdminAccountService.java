package DoAn2026.AuthService.Service;

import DoAn2026.AuthService.Dto.Request.AccountStatusChangeRequest;
import DoAn2026.AuthService.Dto.Response.AccountStatusLogResponse;
import DoAn2026.AuthService.Dto.Response.AdminAccountResponse;
import DoAn2026.AuthService.Dto.Response.LoginHistoryResponse;
import DoAn2026.Common.Dto.PageResponse;

import java.util.List;

public interface AdminAccountService {

    // LOCK: khóa và thu hồi mọi phiên; UNLOCK: mở khóa
    AdminAccountResponse changeStatus(String accountId, AccountStatusChangeRequest request);

    PageResponse<AccountStatusLogResponse> getStatusHistory(String accountId, int page, int size);

    AdminAccountResponse getAccount(String accountId);

    // 20 lần đăng nhập gần nhất, mới nhất trước
    List<LoginHistoryResponse> getLoginHistory(String accountId);
}
