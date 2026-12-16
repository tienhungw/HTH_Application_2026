package DoAn2026.UserService.Service;

import DoAn2026.UserService.Dto.Response.BodyMetricsResponse;
import DoAn2026.UserService.Dto.Response.EmergencyContactResponse;
import DoAn2026.UserService.Dto.Response.UserSummaryResponse;

import java.util.List;

/**
 * Dữ liệu cho service khác (Route, Running, Social, Club) qua /internal/**; chỉ trả đúng trường cần.
 */
public interface InternalUserService {

    BodyMetricsResponse getBodyMetrics(String userId);

    EmergencyContactResponse getDefaultEmergencyContact(String userId);

    List<UserSummaryResponse> getSummaries(List<String> userIds);
}
