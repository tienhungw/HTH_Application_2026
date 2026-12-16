package DoAn2026.DeviceService.Mqtt;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * Một lệnh Dynamic Security của Mosquitto. Chỉ trường khác null mới được ghi ra JSON,
 * mỗi lệnh dùng một tập trường khác nhau (xem tài liệu dynamic-security của Mosquitto).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DynsecCommand {

    public static final String CREATE_ROLE = "createRole";
    public static final String DELETE_ROLE = "deleteRole";
    public static final String CREATE_CLIENT = "createClient";
    public static final String DELETE_CLIENT = "deleteClient";
    public static final String GET_CLIENT = "getClient";
    public static final String DISABLE_CLIENT = "disableClient";
    public static final String ENABLE_CLIENT = "enableClient";
    public static final String SET_CLIENT_PASSWORD = "setClientPassword";

    private String command;
    // Broker trả lại đúng giá trị này trong phản hồi để ghép lệnh với kết quả
    private String correlationData;
    private String username;
    private String password;
    private String clientid;
    private String rolename;
    private List<RoleRef> roles;
    private List<Acl> acls;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RoleRef {
        private String rolename;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Acl {
        public static final String PUBLISH_CLIENT_SEND = "publishClientSend";
        public static final String SUBSCRIBE_PATTERN = "subscribePattern";

        private String acltype;
        private String topic;
        private boolean allow;
    }
}
