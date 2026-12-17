package DoAn2026.SocialService.Validator;

import DoAn2026.Common.Utils.Ids;
import DoAn2026.SocialService.Dto.Request.CreateReportRequest;
import DoAn2026.SocialService.Enums.ReportType;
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
import java.util.EnumSet;
import java.util.Set;

/**
 * targetId theo loại báo cáo: REPORT_* bắt buộc (ràng buộc ck_reports_target), mọi loại có targetId thì phải là ID.
 * Đối tượng có tồn tại hay không kiểm tra ở service (REPORT_TARGET_INVALID). Lỗi gắn vào trường targetId.
 */
@Documented
@Constraint(validatedBy = ValidReportTarget.Validator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidReportTarget {

    String message() default "{social.validation.report.target_invalid}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ValidReportTarget, CreateReportRequest> {

        private static final Set<ReportType> TARGETED =
                EnumSet.of(ReportType.REPORT_USER, ReportType.REPORT_MESSAGE, ReportType.REPORT_CLUB);

        @Override
        public boolean isValid(CreateReportRequest request, ConstraintValidatorContext context) {
            if (request == null || request.getType() == null) {
                // @NotNull của trường type đã báo lỗi
                return true;
            }
            String targetId = request.getTargetId();
            if (!StringUtils.hasText(targetId)) {
                return !TARGETED.contains(request.getType()) || fail(context, "{validation.required}");
            }
            return Ids.isValid(targetId.trim()) || fail(context, context.getDefaultConstraintMessageTemplate());
        }

        private static boolean fail(ConstraintValidatorContext context, String template) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(template).addPropertyNode("targetId").addConstraintViolation();
            return false;
        }
    }
}
