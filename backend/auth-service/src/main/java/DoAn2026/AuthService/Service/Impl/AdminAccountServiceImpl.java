package DoAn2026.AuthService.Service.Impl;

import DoAn2026.AuthService.Dto.Request.AccountStatusChangeRequest;
import DoAn2026.AuthService.Dto.Response.AccountStatusLogResponse;
import DoAn2026.AuthService.Dto.Response.AdminAccountResponse;
import DoAn2026.AuthService.Dto.Response.LoginHistoryResponse;
import DoAn2026.AuthService.Entity.Account;
import DoAn2026.AuthService.Event.AuthEventPublisher;
import DoAn2026.AuthService.Exception.AuthErrorCode;
import DoAn2026.AuthService.Mapper.AccountMapper;
import DoAn2026.AuthService.Repository.AccountRepository;
import DoAn2026.AuthService.Repository.AccountStatusLogRepository;
import DoAn2026.AuthService.Repository.LoginHistoryRepository;
import DoAn2026.AuthService.Service.AccountStatusService;
import DoAn2026.AuthService.Service.AdminAccountService;
import DoAn2026.AuthService.Service.TokenService;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminAccountServiceImpl implements AdminAccountService {

    private final AccountRepository accountRepository;
    private final AccountStatusLogRepository statusLogRepository;
    private final AccountStatusService accountStatusService;
    private final TokenService tokenService;
    private final AuthEventPublisher eventPublisher;
    private final LoginHistoryRepository loginHistoryRepository;

    @Override
    @Transactional
    public AdminAccountResponse changeStatus(String accountId, AccountStatusChangeRequest request) {
        return switch (request.getAction()) {
            case LOCK -> lockAccount(accountId, request);
            case UNLOCK -> unlockAccount(accountId, request);
        };
    }

    private AdminAccountResponse lockAccount(String accountId, AccountStatusChangeRequest request) {
        String adminId = SecurityUtils.getCurrentUserId();
        Account account = loadModifiableAccount(accountId, adminId);

        AccountStatus from = accountStatusService.changeStatus(account, AccountStatus.LOCKED, request.getReason(), adminId);
        // Khóa phải có hiệu lực ngay: thu hồi mọi phiên đang đăng nhập
        tokenService.revokeAll(account.getId());
        eventPublisher.publishAccountStatusChanged(account, from, request.getReason());
        return AccountMapper.toAdminResponse(account);
    }

    private AdminAccountResponse unlockAccount(String accountId, AccountStatusChangeRequest request) {
        String adminId = SecurityUtils.getCurrentUserId();
        Account account = loadModifiableAccount(accountId, adminId);

        AccountStatus from = accountStatusService.changeStatus(account, AccountStatus.ACTIVE, request.getReason(), adminId);
        eventPublisher.publishAccountStatusChanged(account, from, request.getReason());
        return AccountMapper.toAdminResponse(account);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AccountStatusLogResponse> getStatusHistory(String accountId, int page, int size) {
        // Lịch sử vẫn xem được với tài khoản đã xóa (phục vụ tra soát)
        if (!accountRepository.existsById(accountId)) {
            throw new AppException(AuthErrorCode.ACCOUNT_NOT_FOUND);
        }
        return PageResponse.from(statusLogRepository
                .findByAccountIdOrderByCreatedAtDesc(accountId, PageRequest.of(page, size))
                .map(AccountMapper::toLogResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public AdminAccountResponse getAccount(String accountId) {
        return accountRepository.findById(accountId)
                .map(AccountMapper::toAdminResponse)
                .orElseThrow(() -> new AppException(AuthErrorCode.ACCOUNT_NOT_FOUND));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LoginHistoryResponse> getLoginHistory(String accountId) {
        if (!accountRepository.existsById(accountId)) {
            throw new AppException(AuthErrorCode.ACCOUNT_NOT_FOUND);
        }
        String active = tokenService.activeSession(accountId);
        return loginHistoryRepository.findTop20ByAccountIdOrderByLoggedInAtDesc(accountId).stream()
                .map(h -> LoginHistoryResponse.builder()
                        .sessionId(h.getSessionId())
                        .method(h.getMethod())
                        .ipAddress(h.getIpAddress())
                        .userAgent(h.getUserAgent())
                        .loggedInAt(h.getLoggedInAt())
                        .current(h.getSessionId().equals(active))
                        .build())
                .toList();
    }

    // Admin không được tự khóa mình hay khóa admin khác, tránh hệ thống mất hết quyền quản trị
    private Account loadModifiableAccount(String accountId, String adminId) {
        Account account = accountRepository.findById(accountId)
                .filter(a -> a.getDeletedAt() == null)
                .orElseThrow(() -> new AppException(AuthErrorCode.ACCOUNT_NOT_FOUND));
        if (account.getId().equals(adminId) || account.isAdmin()) {
            throw new AppException(AuthErrorCode.CANNOT_MODIFY_ADMIN);
        }
        return account;
    }
}
