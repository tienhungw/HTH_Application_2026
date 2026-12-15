package DoAn2026.Common.Dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * Phân trang theo con trỏ (ví dụ seq của tin nhắn) thay cho OFFSET: không lệch trang khi có dữ liệu mới chen vào.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CursorPageResponse<T> {

    private List<T> items;
    // Truyền lại để lấy trang tiếp theo; null khi hết
    private Long nextCursor;
    private boolean hasMore;
}
