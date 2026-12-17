package DoAn2026.SocialService.Mapper;

import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.SocialService.Dto.Response.FriendRequestResponse;
import DoAn2026.SocialService.Dto.Response.FriendResponse;
import DoAn2026.SocialService.Dto.Response.MessageResponse;
import DoAn2026.SocialService.Dto.Response.RunInvitationResponse;
import DoAn2026.SocialService.Entity.Friendship;
import DoAn2026.SocialService.Entity.Message;
import DoAn2026.SocialService.Entity.RunInvitation;
import DoAn2026.SocialService.Enums.FriendshipStatus;
import DoAn2026.SocialService.Enums.RelationshipStatus;

import java.util.Map;

/**
 * Đổi entity sang DTO. Thông tin người dùng truyền vào dạng map đã lấy bằng một truy vấn IN cho cả trang.
 */
public final class SocialMapper {
    private SocialMapper() {}

    public static RelationshipStatus relationshipOf(String me, String other, Friendship friendship) {
        if (me.equals(other)) {
            return RelationshipStatus.SELF;
        }
        if (friendship == null) {
            return RelationshipStatus.NONE;
        }
        if (friendship.getStatus() == FriendshipStatus.ACCEPTED) {
            return RelationshipStatus.FRIEND;
        }
        return friendship.isRequestedBy(me) ? RelationshipStatus.REQUEST_SENT : RelationshipStatus.REQUEST_RECEIVED;
    }

    public static FriendRequestResponse toFriendRequest(Friendship friendship, String me, UserSummaryResponse other) {
        return FriendRequestResponse.builder()
                .user(other)
                .status(friendship.getStatus())
                .sentByMe(friendship.isRequestedBy(me))
                .createdAt(friendship.getCreatedAt())
                .acceptedAt(friendship.getAcceptedAt())
                .build();
    }

    public static FriendResponse toFriend(Friendship friendship, UserSummaryResponse other, boolean online) {
        return FriendResponse.builder()
                .user(other)
                .friendsSince(friendship.getAcceptedAt())
                .online(online)
                .build();
    }

    public static RunInvitationResponse toRunInvitation(RunInvitation invitation, Map<String, UserSummaryResponse> users) {
        return RunInvitationResponse.builder()
                .id(invitation.getId())
                .inviter(users.get(invitation.getInviterId()))
                .invitee(users.get(invitation.getInviteeId()))
                .message(invitation.getMessage())
                .scheduledAt(invitation.getScheduledAt())
                .routeId(invitation.getRouteId())
                .routeDistanceMeters(invitation.getRouteDistanceMeters())
                .routePolyline(invitation.getRoutePolyline())
                .status(invitation.getStatus())
                .expiresAt(invitation.getExpiresAt())
                .respondedAt(invitation.getRespondedAt())
                .createdAt(invitation.getCreatedAt())
                .build();
    }

    public static MessageResponse toMessage(Message message) {
        if (message == null) {
            return null;
        }
        return MessageResponse.builder()
                .id(message.getId())
                .conversationId(message.getConversationId())
                .seq(message.getSeq())
                .senderId(message.getSenderId())
                .clientMessageId(message.getClientMessageId())
                .type(message.getType())
                .content(message.getContent())
                .mediaUrl(message.getMediaUrl())
                .mediaDurationSeconds(message.getMediaDurationSec() == null ? null : message.getMediaDurationSec().intValue())
                .route(message.getRouteSnapshot())
                .recalled(message.isRecalled())
                .createdAt(message.getCreatedAt())
                .build();
    }
}
