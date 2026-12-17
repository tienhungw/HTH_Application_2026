package DoAn2026.ClubService.Controller;

import DoAn2026.ClubService.Dto.Request.CreateClubRequestRequest;
import DoAn2026.ClubService.Dto.Response.ClubRequestResponse;
import DoAn2026.ClubService.Enums.ClubRequestStatus;
import DoAn2026.ClubService.Service.ClubRequestService;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping(ApiConstants.API_BASE + "/clubs/requests")
@RequiredArgsConstructor
@Tag(name = "Club Request", description = "Người dùng xin lập câu lạc bộ; admin duyệt thì người gửi thành Leader.")
public class ClubRequestController {

    private final ClubRequestService clubRequestService;
    private final MessageTranslator translator;

    @PostMapping
    @Operation(summary = "Gửi yêu cầu tạo CLB",
            description = "Tối đa 3 yêu cầu đang chờ và 5 CLB làm Leader. Tên không trùng CLB đang có hoặc yêu cầu đang chờ.")
    public ResponseEntity<ApiResponse<ClubRequestResponse>> create(@Valid @RequestBody CreateClubRequestRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(clubRequestService.create(request), translator.get("club.request.created.success")));
    }

    @GetMapping("/me")
    @Operation(summary = "Yêu cầu tạo CLB của tôi", description = "Mới nhất trước, lọc theo trạng thái (tùy chọn).")
    public ApiResponse<PageResponse<ClubRequestResponse>> mine(
            @RequestParam(required = false) ClubRequestStatus status,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(clubRequestService.getMyRequests(status, page, size),
                translator.get("club.request.list.success"));
    }

    @DeleteMapping("/{requestId}")
    @Operation(summary = "Hủy yêu cầu tạo CLB", description = "Chỉ yêu cầu đang chờ của chính mình.")
    public ApiResponse<ClubRequestResponse> cancel(@PathVariable @ValidId String requestId) {
        return ApiResponse.success(clubRequestService.cancel(requestId), translator.get("club.request.cancelled.success"));
    }
}
