package DoAn2026.SocialService.Validator;

import DoAn2026.SocialService.Dto.Request.ArticleFeaturedRequest;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Đặt nổi bật thì phải có thứ tự (ràng buộc ck_articles_featured_order). Lỗi gắn vào featuredOrder.
 */
@Documented
@Constraint(validatedBy = FeaturedOrderRequired.Validator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface FeaturedOrderRequired {

    String message() default "{social.validation.article.featured_order_required}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<FeaturedOrderRequired, ArticleFeaturedRequest> {

        @Override
        public boolean isValid(ArticleFeaturedRequest request, ConstraintValidatorContext context) {
            if (request == null || !Boolean.TRUE.equals(request.getFeatured()) || request.getFeaturedOrder() != null) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode("featuredOrder")
                    .addConstraintViolation();
            return false;
        }
    }
}
