package DoAn2026.SocialService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import DoAn2026.SocialService.Dto.Response.FriendshipCheckResponse;
import DoAn2026.SocialService.Service.FriendService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Không đi qua Gateway; InternalTokenFilter của common-lib kiểm tra X-Internal-Token.
 */
@RestController
@RequestMapping(ApiConstants.INTERNAL_BASE + "/social")
@RequiredArgsConstructor
@Tag(name = "Internal", description = "API nội bộ cho service khác, cần header X-Internal-Token.")
public class InternalSocialController {

    private final FriendService friendService;
    private final MessageTranslator translator;

    @GetMapping("/friendships/check")
    @Operation(summary = "Hai người có phải bạn bè không")
    public ApiResponse<FriendshipCheckResponse> checkFriendship(
            @RequestParam @NotNull(message = "{validation.not_null}") @ValidId String userA,
            @RequestParam @NotNull(message = "{validation.not_null}") @ValidId String userB) {
        return ApiResponse.success(friendService.checkFriendship(userA, userB),
                translator.get("social.internal.friendship.success"));
    }

    @GetMapping("/users/{userId}/friend-ids")
    @Operation(summary = "Danh sách id bạn bè", description = "Tối đa app.social.max-friends id.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
            content = @Content(schema = @Schema(implementation = FriendIdsDoc.class)))
    public ApiResponse<List<String>> friendIds(@PathVariable @ValidId String userId) {
        return ApiResponse.success(friendService.getFriendIds(userId),
                translator.get("social.internal.friend_ids.success"));
    }

    /**
     * Chỉ để Swagger mô tả response như trước khi đổi kiểu ID (schema ApiResponseListUUID, phần tử string/uuid).
     */
    @Schema(name = "ApiResponseListUUID")
    static class FriendIdsDoc {
        public Integer code;
        public String message;
        @ArraySchema(schema = @Schema(format = "uuid"))
        public List<String> result;
        public java.util.Map<String, String> errors;
        public java.time.LocalDateTime timestamp;
    }
}
