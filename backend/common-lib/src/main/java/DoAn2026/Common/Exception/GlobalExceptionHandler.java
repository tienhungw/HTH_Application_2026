package DoAn2026.Common.Exception;

import DoAn2026.Common.Dto.ApiResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Đổi mọi exception thành ApiResponse. Message lấy từ MessageSource theo Accept-Language.
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final MessageSource messageSource;

    @ExceptionHandler(AppException.class)
    public ResponseEntity<ApiResponse<Object>> handleApp(AppException ex) {
        ErrorCode code = ex.getErrorCode();
        ApiResponse<Object> body = ApiResponse.error(code.getCode(), translate(code.getMessageKey(), ex.getArgs()));
        if (ex.getDetails() != null) {
            body.setResult(ex.getDetails());
        }
        return ResponseEntity.status(code.getHttpStatus()).body(body);
    }

    // Lỗi validation chỉ phát hiện được ở service (cần dữ liệu trong database): trả cùng dạng 1001 như @Valid
    @ExceptionHandler(FieldValidationException.class)
    public ResponseEntity<ApiResponse<Object>> handleFieldValidation(FieldValidationException ex) {
        return validationError(Map.of(ex.getField(), translate(ex.getMessageKey(), null)));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Object>> handleInvalidBody(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            // Mỗi trường chỉ giữ lỗi đầu tiên cho gọn
            errors.putIfAbsent(fe.getField(), fe.getDefaultMessage());
        }
        ex.getBindingResult().getGlobalErrors()
                .forEach(ge -> errors.putIfAbsent(ge.getObjectName(), ge.getDefaultMessage()));
        return validationError(errors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Object>> handleConstraint(ConstraintViolationException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (ConstraintViolation<?> v : ex.getConstraintViolations()) {
            errors.putIfAbsent(lastNode(v.getPropertyPath()), v.getMessage());
        }
        return validationError(errors);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiResponse<Object>> handleMethodValidation(HandlerMethodValidationException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getAllValidationResults().forEach(r -> {
            String name = r.getMethodParameter().getParameterName();
            r.getResolvableErrors().forEach(e -> errors.putIfAbsent(name, e.getDefaultMessage()));
        });
        return validationError(errors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Object>> handleNotReadable(HttpMessageNotReadableException ex) {
        return build(CommonErrorCode.MALFORMED_REQUEST);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Object>> handleMissingParam(MissingServletRequestParameterException ex) {
        return validationError(Map.of(ex.getParameterName(), translate("validation.required", null)));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Object>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return validationError(Map.of(ex.getName(), translate("validation.type_mismatch", null)));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Object>> handleAccessDenied(AccessDeniedException ex) {
        return build(CommonErrorCode.FORBIDDEN);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Object>> handleAuthentication(AuthenticationException ex) {
        return build(CommonErrorCode.UNAUTHENTICATED);
    }

    @ExceptionHandler({DataIntegrityViolationException.class, ObjectOptimisticLockingFailureException.class})
    public ResponseEntity<ApiResponse<Object>> handleConflict(Exception ex) {
        log.warn("Conflict: {}", ex.getMessage());
        return build(CommonErrorCode.CONFLICT);
    }

    // Sai method (ví dụ GET vào API chỉ nhận POST) là lỗi của client, không phải lỗi 500
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Object>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return build(CommonErrorCode.METHOD_NOT_ALLOWED);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Object>> handleNoResource(NoResourceFoundException ex) {
        return build(CommonErrorCode.RESOURCE_NOT_FOUND);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Object>> handleUnknown(Exception ex) {
        // Log đầy đủ stack trace, nhưng không bao giờ trả stack trace cho client
        log.error("Unhandled exception", ex);
        return build(CommonErrorCode.INTERNAL_ERROR);
    }

    private ResponseEntity<ApiResponse<Object>> validationError(Map<String, String> errors) {
        CommonErrorCode code = CommonErrorCode.VALIDATION_FAILED;
        ApiResponse<Object> body = ApiResponse.error(code.getCode(), translate(code.getMessageKey(), null));
        body.setErrors(errors);
        return ResponseEntity.status(code.getHttpStatus()).body(body);
    }

    private ResponseEntity<ApiResponse<Object>> build(ErrorCode code) {
        return ResponseEntity.status(code.getHttpStatus())
                .body(ApiResponse.error(code.getCode(), translate(code.getMessageKey(), null)));
    }

    private String translate(String key, Object[] args) {
        return messageSource.getMessage(key, args, key, LocaleContextHolder.getLocale());
    }

    private static String lastNode(Path path) {
        String name = null;
        for (Path.Node node : path) {
            name = node.getName();
        }
        return name == null ? path.toString() : name;
    }
}
