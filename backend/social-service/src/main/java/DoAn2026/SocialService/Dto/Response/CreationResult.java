package DoAn2026.SocialService.Dto.Response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Kết quả nội bộ để controller chọn HTTP 201 hay 200, không trả ra ngoài.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreationResult<T> {

    private T body;
    // true: vừa tạo mới (HTTP 201); false: đã tồn tại hoặc xử lý theo cách khác (HTTP 200)
    private boolean created;
}
