package DoAn2026.Common.Configuration;

import DoAn2026.Common.Utils.Ids;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.InitBinder;

import java.beans.PropertyEditorSupport;

/**
 * Tham số đường dẫn, query, header kiểu String: giá trị có dạng ID thì cắt khoảng trắng và đổi chữ thường trước khi
 * vào controller, để "ABC-..." và "abc-..." là cùng một ID (như trước khi ID là String). Giá trị không có dạng ID giữ
 * nguyên (từ khóa tìm kiếm, tên...), @ValidId báo lỗi nếu tham số đó phải là ID.
 */
@ControllerAdvice
public class IdBindingAdvice {

    @InitBinder
    public void normalizeIds(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new PropertyEditorSupport() {
            @Override
            public void setAsText(String text) {
                setValue(Ids.normalizeIfValid(text));
            }
        });
    }
}
