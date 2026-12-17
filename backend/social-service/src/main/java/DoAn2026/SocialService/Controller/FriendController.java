package DoAn2026.SocialService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import DoAn2026.SocialService.Dto.Request.RespondRequest;
import DoAn2026.SocialService.Dto.Request.SendFriendRequestRequest;
import DoAn2026.SocialService.Dto.Response.CreationResult;
import DoAn2026.SocialService.Dto.Response.FriendRequestResponse;
import DoAn2026.SocialService.Dto.Response.FriendResponse;
import DoAn2026.SocialService.Dto.Response.RelationshipResponse;
import DoAn2026.SocialService.Dto.Response.UserSearchItemResponse;
import DoAn2026.SocialService.Enums.ListDirection;
import DoAn2026.SocialService.Enums.RespondAction;
import DoAn2026.SocialService.Service.FriendService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping(ApiConstants.API_BASE)
@RequiredArgsConstructor
@Tag(name = "Bạn bè", description = "Lời mời kết bạn, danh sách bạn bè, hủy kết bạn, tìm người dùng và xem quan hệ")
public class FriendController {

    private final FriendService friendService;
    private final MessageTranslator translator;

    @PostMapping("/friends/requests")
    @Operation(summary = "Gửi lời mời kết bạn",
            description = "201 khi tạo lời mời mới. Nếu người kia đã mời bạn trước thì tự động thành bạn bè, "
                    + "trả 200 với status = ACCEPTED.")
    public ResponseEntity<ApiResponse<FriendRequestResponse>> sendRequest(@Valid @RequestBody SendFriendRequestRequest request) {
        CreationResult<FriendRequestResponse> result = friendService.sendRequest(request);
        return ResponseEntity.status(result.isCreated() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(ApiResponse.success(result.getBody(), translator.get(result.isCreated()
                        ? "social.friend.request.sent.success" : "social.friend.request.accepted.success")));
    }

    @GetMapping("/friends/requests")
    @Operation(summary = "Lời mời kết bạn đã nhận / đã gửi",
            description = "direction = RECEIVED (mặc định) hoặc SENT. Mới nhất trước. "
                    + "Thay GET /friends/requests/received và /friends/requests/sent.")
    public ApiResponse<PageResponse<FriendRequestResponse>> requests(
            @RequestParam(defaultValue = "RECEIVED") ListDirection direction,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        PageResponse<FriendRequestResponse> result = direction == ListDirection.SENT
                ? friendService.getSentRequests(page, size)
                : friendService.getReceivedRequests(page, size);
        return ApiResponse.success(result, translator.get("social.friend.request.list.success"));
    }

    @PatchMapping("/friends/requests/{userId}")
    @Operation(summary = "Chấp nhận / từ chối lời mời kết bạn",
            description = "userId là người đã gửi lời mời cho bạn. action = ACCEPT: trả thông tin bạn mới; DECLINE: "
                    + "result rỗng, người gửi không nhận thông báo. Thay POST .../accept và .../decline.")
    public ApiResponse<FriendResponse> respond(@PathVariable @ValidId String userId, @Valid @RequestBody RespondRequest request) {
        if (request.getAction() == RespondAction.ACCEPT) {
            return ApiResponse.success(friendService.acceptRequest(userId),
                    translator.get("social.friend.request.accepted.success"));
        }
        friendService.declineRequest(userId);
        return ApiResponse.success(null, translator.get("social.friend.request.declined.success"));
    }

    @DeleteMapping("/friends/requests/{userId}")
    @Operation(summary = "Thu hồi lời mời đã gửi", description = "userId là người bạn đã gửi lời mời.")
    public ApiResponse<Void> cancel(@PathVariable @ValidId String userId) {
        friendService.cancelRequest(userId);
        return ApiResponse.success(null, translator.get("social.friend.request.cancelled.success"));
    }

    @GetMapping("/friends")
    @Operation(summary = "Danh sách bạn bè", description = "Sắp theo tên; online = đang mở ứng dụng.")
    public ApiResponse<PageResponse<FriendResponse>> friends(
            @Parameter(description = "Lọc theo tên (tùy chọn)")
            @RequestParam(required = false) @Size(max = 100, message = "{validation.size.max}") String keyword,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(friendService.getFriends(keyword, page, size),
                translator.get("social.friend.list.success"));
    }

    @DeleteMapping("/friends/{userId}")
    @Operation(summary = "Hủy kết bạn",
            description = "Lời mời chạy đang chờ giữa hai người bị hủy. Cuộc trò chuyện vẫn đọc được nhưng không gửi được tin mới.")
    public ApiResponse<Void> unfriend(@PathVariable @ValidId String userId) {
        friendService.unfriend(userId);
        return ApiResponse.success(null, translator.get("social.friend.removed.success"));
    }

    // ---------- Tìm người dùng (trước đây SocialUserController, đường dẫn giữ nguyên) ----------

    @GetMapping("/social/users/search")
    @Operation(summary = "Tìm người dùng theo tên",
            description = "Chỉ người đang hoạt động, không gồm chính bạn. Kèm quan hệ của bạn với từng người.")
    public ApiResponse<PageResponse<UserSearchItemResponse>> search(
            @Parameter(description = "Từ khóa trong tên hiển thị")
            @RequestParam @NotBlank(message = "{validation.required}")
            @Size(min = 1, max = 100, message = "{validation.size}") String keyword,
            @Parameter(description = "true: bỏ người đã là bạn bè (bộ lọc \"Chưa là bạn bè\")")
            @RequestParam(defaultValue = "false") boolean excludeFriends,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(friendService.searchUsers(keyword, excludeFriends, page, size),
                translator.get("social.user.search.success"));
    }

    @GetMapping("/social/users/suggestions")
    @Operation(summary = "Gợi ý kết bạn",
            description = "Người dùng đang hoạt động chưa có quan hệ với bạn (chưa là bạn, chưa có lời mời ở cả hai chiều). "
                    + "Nhiều bạn chung xếp trước, rồi theo tên. relationship luôn là NONE.")
    public ApiResponse<PageResponse<UserSearchItemResponse>> suggestions(
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(friendService.suggestUsers(page, size),
                translator.get("social.user.search.success"));
    }

    @GetMapping("/social/users/{userId}/relationship")
    @Operation(summary = "Quan hệ với một người",
            description = "NONE, FRIEND, REQUEST_SENT, REQUEST_RECEIVED hoặc SELF (xem chính mình), kèm số bạn bè.")
    public ApiResponse<RelationshipResponse> relationship(@PathVariable @ValidId String userId) {
        return ApiResponse.success(friendService.getRelationship(userId),
                translator.get("social.user.relationship.success"));
    }
}
