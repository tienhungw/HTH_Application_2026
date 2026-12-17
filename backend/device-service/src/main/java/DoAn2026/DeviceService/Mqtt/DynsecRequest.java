package DoAn2026.DeviceService.Mqtt;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * Message gửi vào $CONTROL/dynamic-security/v1: {"commands":[...]}. Broker thực hiện lần lượt từng lệnh.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DynsecRequest {

    private List<DynsecCommand> commands;
}
