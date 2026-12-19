package DoAn2026.RunningService.Service;

import DoAn2026.Common.Event.Payload.DevicePayloads.DeviceStatusChangedPayload;
import DoAn2026.Common.Event.Payload.DevicePayloads.TelemetryReceivedPayload;

/**
 * Dữ liệu từ thiết bị IoT (nguồn GPS duy nhất): tính quãng đường, nhịp độ, calo, tự kết thúc khi tới đích.
 */
public interface RunTelemetryService {

    void process(TelemetryReceivedPayload payload);

    void onDeviceStatusChanged(DeviceStatusChangedPayload payload);
}
