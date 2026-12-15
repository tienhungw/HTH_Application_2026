package DoAn2026.Common.Utils;

import DoAn2026.Common.Exception.FieldValidationException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdsTest {

    @Test
    void newId_isCanonicalLowercaseAndUnique() {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String id = Ids.newId();
            assertThat(id).hasSize(Ids.LENGTH).isEqualTo(id.toLowerCase()).matches("[0-9a-f-]{36}");
            assertThat(Ids.isValid(id)).isTrue();
            ids.add(id);
        }
        assertThat(ids).hasSize(1000);
    }

    @Test
    void isValid_onlyCanonical36Chars() {
        assertThat(Ids.isValid("0D6F3A52-8F0E-4C55-9A51-3C2B7F1E9D10")).isTrue();
        assertThat(Ids.isValid(null)).isFalse();
        assertThat(Ids.isValid("abc")).isFalse();
        assertThat(Ids.isValid(" 0d6f3a52-8f0e-4c55-9a51-3c2b7f1e9d10")).isFalse();
        assertThat(Ids.isValid("0d6f3a528f0e4c559a513c2b7f1e9d10")).isFalse();
        // UUID.fromString chấp nhận dạng thiếu số 0 này; ID chuỗi thì không
        assertThat(Ids.isValid("1-1-1-1-1")).isFalse();
        assertThat(Ids.isValid("0d6f3a52-8f0e-4c55-9a51-3c2b7f1e9d1g")).isFalse();
    }

    @Test
    void normalize_trimsAndLowercases() {
        assertThat(Ids.normalize("  0D6F3A52-8F0E-4C55-9A51-3C2B7F1E9D10 ")).isEqualTo("0d6f3a52-8f0e-4c55-9a51-3c2b7f1e9d10");
        assertThat(Ids.normalizeIfValid(" 0D6F3A52-8F0E-4C55-9A51-3C2B7F1E9D10")).isEqualTo("0d6f3a52-8f0e-4c55-9a51-3c2b7f1e9d10");
        assertThat(Ids.normalizeIfValid("runner")).isEqualTo("runner");
        assertThat(Ids.normalizeIfValid(null)).isNull();
    }

    @Test
    void normalize_invalidThrows() {
        assertThatThrownBy(() -> Ids.normalize("abc")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Ids.normalize(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Ids.normalize("abc", "userId"))
                .isInstanceOfSatisfying(FieldValidationException.class, e -> {
                    assertThat(e.getField()).isEqualTo("userId");
                    assertThat(e.getMessageKey()).isEqualTo("validation.type_mismatch");
                });
    }

    /**
     * Cặp ID (bạn bè, cuộc trò chuyện) lưu user_low/user_high theo thứ tự so sánh không dấu của UUID cũ. So sánh chuỗi
     * chữ thường phải cho cùng thứ tự, kể cả khi bit cao nhất bật (UUID.compareTo so sánh có dấu thì khác).
     */
    @Test
    void stringOrder_equalsUnsignedUuidOrder() {
        List<String> samples = new ArrayList<>(List.of(
                "00000000-0000-0000-0000-000000000000",
                "7fffffff-ffff-ffff-ffff-ffffffffffff",
                "80000000-0000-0000-0000-000000000000",
                "ffffffff-ffff-ffff-ffff-ffffffffffff",
                "0d6f3a52-8f0e-4c55-9a51-3c2b7f1e9d10",
                "0d6f3a52-8f0e-4c55-ea51-3c2b7f1e9d10",
                "f0000000-0000-0000-0000-000000000001",
                "a0000000-0000-0000-8000-000000000000"));
        for (int i = 0; i < 300; i++) {
            samples.add(Ids.newId());
        }
        for (String a : samples) {
            for (String b : samples) {
                assertThat(Integer.signum(a.compareTo(b))).as("%s vs %s", a, b)
                        .isEqualTo(Integer.signum(unsignedCompare(UUID.fromString(a), UUID.fromString(b))));
            }
        }
    }

    // Cách so sánh của UuidPair trước khi đổi sang String
    private static int unsignedCompare(UUID a, UUID b) {
        int high = Long.compareUnsigned(a.getMostSignificantBits(), b.getMostSignificantBits());
        return high != 0 ? high : Long.compareUnsigned(a.getLeastSignificantBits(), b.getLeastSignificantBits());
    }
}
