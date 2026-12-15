package DoAn2026.Common.Dto;

import DoAn2026.Common.Utils.TimeUtils;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Format trả về của mọi API, cả thành công lẫn lỗi.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApiResponse<T> {

    public static final int SUCCESS_CODE = 1000;

    private int code;
    private String message;
    private T result;

    // Chỉ có khi lỗi validation: tên trường -> thông báo
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Map<String, String> errors;

    @Builder.Default
    private LocalDateTime timestamp = TimeUtils.now();

    public static <T> ApiResponse<T> success(T result) {
        return success(result, "Success");
    }

    public static <T> ApiResponse<T> success(T result, String message) {
        return ApiResponse.<T>builder()
                .code(SUCCESS_CODE)
                .message(message)
                .result(result)
                .build();
    }

    public static <T> ApiResponse<T> error(int code, String message) {
        return ApiResponse.<T>builder()
                .code(code)
                .message(message)
                .build();
    }
}
