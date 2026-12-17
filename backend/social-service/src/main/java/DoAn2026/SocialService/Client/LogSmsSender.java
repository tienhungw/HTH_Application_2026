package DoAn2026.SocialService.Client;

import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.TextUtils;
import lombok.extern.slf4j.Slf4j;


/**
 * SMS giả cho dev và demo: chỉ ghi log (số điện thoại đã che), luôn thành công.
 */
@Slf4j
public class LogSmsSender implements SmsSender {

    @Override
    public SmsResult send(String phoneNumber, String content) {
        log.info("[SMS] to={} content=\"{}\"", TextUtils.maskPhone(phoneNumber), content);
        return new SmsResult(true, "log-" + Ids.newId(), null);
    }
}
