package DoAn2026.SocialService.Service;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.SocialService.Dto.Request.SendFriendRequestRequest;
import DoAn2026.SocialService.Dto.Response.CreationResult;
import DoAn2026.SocialService.Dto.Response.FriendRequestResponse;
import DoAn2026.SocialService.Dto.Response.FriendResponse;
import DoAn2026.SocialService.Dto.Response.FriendshipCheckResponse;
import DoAn2026.SocialService.Dto.Response.RelationshipResponse;
import DoAn2026.SocialService.Dto.Response.UserSearchItemResponse;

import java.util.List;

public interface FriendService {

    // created = false khi người kia đã gửi lời mời cho mình trước: tự động chấp nhận
    CreationResult<FriendRequestResponse> sendRequest(SendFriendRequestRequest request);

    PageResponse<FriendRequestResponse> getReceivedRequests(int page, int size);

    PageResponse<FriendRequestResponse> getSentRequests(int page, int size);

    FriendResponse acceptRequest(String requesterId);

    void declineRequest(String requesterId);

    void cancelRequest(String targetUserId);

    PageResponse<FriendResponse> getFriends(String keyword, int page, int size);

    void unfriend(String friendUserId);

    // ---------- Tìm người, quan hệ (trước đây SocialUserService) ----------

    PageResponse<UserSearchItemResponse> searchUsers(String keyword, boolean excludeFriends, int page, int size);

    // Gợi ý kết bạn: người chưa có quan hệ với mình, nhiều bạn chung trước
    PageResponse<UserSearchItemResponse> suggestUsers(int page, int size);

    RelationshipResponse getRelationship(String userId);

    // ---------- Cho service khác qua /internal/social (trước đây InternalSocialService) ----------

    FriendshipCheckResponse checkFriendship(String userA, String userB);

    List<String> getFriendIds(String userId);
}
