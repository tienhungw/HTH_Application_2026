package DoAn2026.SocialService.Validator;

import DoAn2026.SocialService.Dto.Request.UpdateReportStatusRequest;
import DoAn2026.SocialService.Enums.ReportStatus;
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
 * Kiểm tra chéo status và adminNote khi admin xử lý báo cáo:
 * - status không được là PENDING (admin không đưa báo cáo về trạng thái chờ);
 * - kết thúc (RESOLVED, REJECTED) thì bắt buộc ghi chú, vì người gửi cần biết lý do.
 */
@Documented
@Constraint(validatedBy = AdminNoteRequired.Validator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface AdminNoteRequired {

    String message() default "{social.validation.report.admin_note_required}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<AdminNoteRequired, UpdateReportStatusRequest> {

        @Override
        public boolean isValid(UpdateReportStatusRequest request, ConstraintValidatorContext context) {
            if (request == null || request.getStatus() == null) {
                // @NotNull của trường status đã báo lỗi
                return true;
            }
            if (request.getStatus() == ReportStatus.PENDING) {
                return fail(context, "status", "{social.validation.report.status_not_allowed}");
            }
            boolean closing = request.getStatus() == ReportStatus.RESOLVED || request.getStatus() == ReportStatus.REJECTED;
            if (closing && !StringUtils.hasText(request.getAdminNote())) {
                return fail(context, "adminNote", context.getDefaultConstraintMessageTemplate());
            }
            return true;
        }

        private static boolean fail(ConstraintValidatorContext context, String field, String template) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(template).addPropertyNode(field).addConstraintViolation();
            return false;
        }
    }
}
