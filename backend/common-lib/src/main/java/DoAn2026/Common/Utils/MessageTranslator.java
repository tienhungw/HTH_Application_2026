package DoAn2026.Common.Utils;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

/**
 * Dịch message thành công theo Accept-Language của request hiện tại. Bean do CommonWebAutoConfiguration tạo.
 */
public class MessageTranslator {

    private final MessageSource messageSource;

    public MessageTranslator(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    public String get(String key, Object... args) {
        return messageSource.getMessage(key, args.length == 0 ? null : args, key, LocaleContextHolder.getLocale());
    }
}
