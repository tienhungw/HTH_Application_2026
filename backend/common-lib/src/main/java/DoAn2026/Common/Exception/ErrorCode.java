package DoAn2026.Common.Exception;

import org.springframework.http.HttpStatus;

/**
 * Mã lỗi nghiệp vụ. Dải mã: 1xxx dùng chung, 2xxx Auth, 3xxx User, 4xxx Social,
 * 5xxx Club, 6xxx Device, 7xxx Running. Mỗi service tạo enum riêng implements interface này.
 */
public interface ErrorCode {

    int getCode();

    HttpStatus getHttpStatus();

    // Key i18n, tra trong MessageSource theo Accept-Language
    String getMessageKey();
}
