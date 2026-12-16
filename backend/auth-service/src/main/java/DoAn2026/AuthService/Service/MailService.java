package DoAn2026.AuthService.Service;

import DoAn2026.AuthService.Configuration.AuthConfig;
import DoAn2026.AuthService.Configuration.AuthProperties.OtpProperties;
import DoAn2026.AuthService.Enums.OtpPurpose;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Gửi mail OTP bất đồng bộ trên pool riêng. Locale truyền vào vì thread gửi mail không có LocaleContext
 * của request. Lỗi gửi chỉ được log, không làm hỏng request.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MailService {

    private static final String TEMPLATE_PREFIX = "email/otp-";

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final MessageSource messageSource;
    private final OtpProperties otpProperties;

    @Value("${app.mail.from:no-reply@doan2026.local}")
    private String fromAddress;

    @Async(AuthConfig.MAIL_EXECUTOR)
    public void sendOtpEmail(String to, OtpPurpose purpose, String code, Locale locale) {
        try {
            boolean english = Locale.ENGLISH.getLanguage().equals(locale.getLanguage());
            Locale mailLocale = english ? Locale.ENGLISH : Locale.forLanguageTag("vi");

            Context context = new Context(mailLocale);
            context.setVariable("code", code);
            context.setVariable("purpose", message("mail.otp.purpose." + purpose.name(), mailLocale));
            context.setVariable("expiresInMinutes", otpProperties.getTtl().toMinutes());
            String html = templateEngine.process(TEMPLATE_PREFIX + (english ? "en" : "vi"), context);

            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, StandardCharsets.UTF_8.name());
            helper.setFrom(fromAddress);
            helper.setTo(to);
            helper.setSubject(message("mail.otp.subject", mailLocale));
            helper.setText(html, true);
            mailSender.send(mime);
            log.info("OTP email ({}) sent", purpose);
        } catch (Exception e) {
            // Lỗi SMTP không được làm hỏng request: người dùng có thể bấm gửi lại sau thời gian chờ
            log.error("Failed to send OTP email ({})", purpose, e);
        }
    }

    private String message(String key, Locale locale) {
        return messageSource.getMessage(key, null, key, locale);
    }
}
