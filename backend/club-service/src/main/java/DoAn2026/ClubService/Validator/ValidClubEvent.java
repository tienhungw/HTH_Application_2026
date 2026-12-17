package DoAn2026.ClubService.Validator;

import DoAn2026.ClubService.Dto.Request.ClubEventRequest;
import DoAn2026.ClubService.Enums.ClubEventType;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import org.springframework.util.StringUtils;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Kiểm tra chéo các trường của ClubEventRequest, lỗi gắn vào đúng trường để app hiển thị:
 * quãng đường mục tiêu theo loại sự kiện, endAt sau startAt, ảnh bìa đi cặp.
 * Khoảng giá trị theo cấu hình và so với thời điểm hiện tại kiểm tra ở service.
 */
@Documented
@Constraint(validatedBy = ValidClubEvent.Validator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidClubEvent {

    String message() default "{validation.pattern.invalid}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ValidClubEvent, ClubEventRequest> {

        @Override
        public boolean isValid(ClubEventRequest request, ConstraintValidatorContext context) {
            if (request == null) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            boolean valid = true;
            if (request.getType() == ClubEventType.FASTEST_TIME && request.getTargetDistanceMeters() == null) {
                valid = fail(context, "targetDistanceMeters", "{validation.required}");
            }
            if (request.getType() == ClubEventType.DISTANCE_CHALLENGE && request.getTargetDistanceMeters() != null) {
                valid = fail(context, "targetDistanceMeters", "{club.validation.event.target_must_be_empty}");
            }
            if (request.getStartAt() != null && request.getEndAt() != null
                    && !request.getEndAt().isAfter(request.getStartAt())) {
                valid = fail(context, "endAt", "{club.validation.event.end_before_start}");
            }
            boolean hasId = StringUtils.hasText(request.getCoverPublicId());
            boolean hasUrl = StringUtils.hasText(request.getCoverUrl());
            if (hasId != hasUrl) {
                valid = fail(context, hasId ? "coverUrl" : "coverPublicId", "{club.validation.event.cover_pair}");
            }
            return valid;
        }

        private static boolean fail(ConstraintValidatorContext context, String field, String template) {
            context.buildConstraintViolationWithTemplate(template).addPropertyNode(field).addConstraintViolation();
            return false;
        }
    }
}
