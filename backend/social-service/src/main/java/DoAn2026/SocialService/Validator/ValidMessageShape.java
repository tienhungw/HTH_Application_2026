package DoAn2026.SocialService.Validator;

import DoAn2026.SocialService.Configuration.SocialServiceProperties.SocialProperties;
import DoAn2026.SocialService.Dto.Request.SendMessageRequest;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import org.hibernate.validator.constraintvalidation.HibernateConstraintValidatorContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.net.URI;

/**
 * Kiểm tra chéo các trường của SendMessageRequest theo loại tin. Lỗi gắn vào đúng trường để app hiển thị.
 * Phần cần cấu hình hoặc ngữ cảnh (đúng cloud, đúng thư mục của cuộc trò chuyện) kiểm tra ở service (INVALID_MEDIA).
 */
@Documented
@Constraint(validatedBy = ValidMessageShape.Validator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidMessageShape {

    String message() default "{validation.pattern.invalid}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ValidMessageShape, SendMessageRequest> {

        private static final String CLOUDINARY_HOST = "res.cloudinary.com";

        private int messageMaxLength = 2000;
        private int voiceMaxSeconds = 60;

        // Spring tiêm cấu hình khi chạy trong ứng dụng; khi test thì dùng giá trị mặc định
        @Autowired(required = false)
        public void setProperties(SocialProperties properties) {
            this.messageMaxLength = properties.getMessageMaxLength();
            this.voiceMaxSeconds = properties.getVoiceMaxSeconds();
        }

        @Override
        public boolean isValid(SendMessageRequest request, ConstraintValidatorContext context) {
            if (request == null || request.getType() == null) {
                // @NotNull của trường type đã báo lỗi
                return true;
            }
            context.disableDefaultConstraintViolation();
            Checker checker = new Checker(context);
            switch (request.getType()) {
                case TEXT -> {
                    String content = request.getContent() == null ? "" : request.getContent().trim();
                    if (content.isEmpty()) {
                        checker.fail("content", "{validation.required}");
                    } else if (content.length() > messageMaxLength) {
                        checker.failWithMax("content", "{social.validation.message.content_too_long}", messageMaxLength);
                    }
                    checker.mustBeEmpty("mediaPublicId", request.getMediaPublicId());
                    checker.mustBeEmpty("mediaUrl", request.getMediaUrl());
                    checker.mustBeEmpty("mediaDurationSeconds", request.getMediaDurationSeconds());
                    checker.mustBeEmpty("runId", request.getRunId());
                }
                case IMAGE, VOICE -> {
                    checker.mustBeEmpty("content", request.getContent());
                    checker.mustBeEmpty("runId", request.getRunId());
                    if (!StringUtils.hasText(request.getMediaPublicId())) {
                        checker.fail("mediaPublicId", "{validation.required}");
                    }
                    if (!StringUtils.hasText(request.getMediaUrl())) {
                        checker.fail("mediaUrl", "{validation.required}");
                    } else if (!isCloudinaryHttpsUrl(request.getMediaUrl())) {
                        checker.fail("mediaUrl", "{social.validation.message.media_url_invalid}");
                    }
                    if (request.getType() == DoAn2026.SocialService.Enums.MessageType.VOICE) {
                        Integer duration = request.getMediaDurationSeconds();
                        if (duration == null) {
                            checker.fail("mediaDurationSeconds", "{validation.required}");
                        } else if (duration < 1 || duration > voiceMaxSeconds) {
                            checker.failWithMax("mediaDurationSeconds",
                                    "{social.validation.message.voice_duration_invalid}", voiceMaxSeconds);
                        }
                    } else {
                        checker.mustBeEmpty("mediaDurationSeconds", request.getMediaDurationSeconds());
                    }
                }
                case ROUTE -> {
                    if (request.getRunId() == null) {
                        checker.fail("runId", "{validation.required}");
                    }
                    checker.mustBeEmpty("content", request.getContent());
                    checker.mustBeEmpty("mediaPublicId", request.getMediaPublicId());
                    checker.mustBeEmpty("mediaUrl", request.getMediaUrl());
                    checker.mustBeEmpty("mediaDurationSeconds", request.getMediaDurationSeconds());
                }
                // Thẻ lời mời chạy chỉ do hệ thống tạo khi mời chạy, app không gửi trực tiếp
                case INVITE -> checker.fail("type", "{validation.pattern}");
            }
            return checker.valid;
        }

        // Ảnh/âm thanh phải là link HTTPS của Cloudinary: không cho chèn link tùy ý vào tin nhắn
        static boolean isCloudinaryHttpsUrl(String url) {
            try {
                URI uri = URI.create(url.trim());
                return "https".equalsIgnoreCase(uri.getScheme()) && CLOUDINARY_HOST.equalsIgnoreCase(uri.getHost());
            } catch (IllegalArgumentException e) {
                return false;
            }
        }

        private static final class Checker {
            private final ConstraintValidatorContext context;
            private boolean valid = true;

            private Checker(ConstraintValidatorContext context) {
                this.context = context;
            }

            void fail(String field, String messageTemplate) {
                valid = false;
                context.buildConstraintViolationWithTemplate(messageTemplate).addPropertyNode(field).addConstraintViolation();
            }

            void failWithMax(String field, String messageTemplate, int max) {
                context.unwrap(HibernateConstraintValidatorContext.class).addMessageParameter("max", max);
                fail(field, messageTemplate);
            }

            // Trường không dùng cho loại tin này phải để trống, tránh app gửi nhầm dữ liệu
            void mustBeEmpty(String field, Object value) {
                boolean empty = value == null || (value instanceof String s && s.isBlank());
                if (!empty) {
                    fail(field, "{social.validation.message.must_be_empty}");
                }
            }
        }
    }
}
