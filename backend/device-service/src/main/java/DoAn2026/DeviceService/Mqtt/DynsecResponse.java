package DoAn2026.DeviceService.Mqtt;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * Message broker trả về trên $CONTROL/dynamic-security/v1/response: {"responses":[...]}.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DynsecResponse {

    private List<Result> responses;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Result {
        private String command;
        // Có giá trị nghĩa là lệnh thất bại, ví dụ "Client already exists"
        private String error;
        private String correlationData;
        private JsonNode data;
    }
}
