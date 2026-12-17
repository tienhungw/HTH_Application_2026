package DoAn2026.ClubService.Mapper;

import DoAn2026.ClubService.Dto.Response.AdminClubDetailResponse;
import DoAn2026.ClubService.Dto.Response.AdminClubRequestResponse;
import DoAn2026.ClubService.Dto.Response.AdminClubSummaryResponse;
import DoAn2026.ClubService.Dto.Response.ClubDetailResponse;
import DoAn2026.ClubService.Dto.Response.ClubMemberResponse;
import DoAn2026.ClubService.Dto.Response.ClubPostResponse;
import DoAn2026.ClubService.Dto.Response.ClubRequestResponse;
import DoAn2026.ClubService.Dto.Response.ClubScheduleResponse;
import DoAn2026.ClubService.Dto.Response.ClubSummaryResponse;
import DoAn2026.ClubService.Dto.Response.InvitationResponse;
import DoAn2026.ClubService.Dto.Response.JoinRequestResponse;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubInvitation;
import DoAn2026.ClubService.Entity.ClubJoinRequest;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Entity.ClubPost;
import DoAn2026.ClubService.Entity.ClubRequest;
import DoAn2026.ClubService.Entity.ClubTrainingSchedule;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.MembershipStatus;
import DoAn2026.ClubService.Utils.ScheduleUtils;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Utils.TextUtils;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Entity -> DTO. Tên người dùng truyền vào dạng Map đã lấy cho cả trang (một truy vấn IN).
 */
public final class ClubMapper {
    private ClubMapper() {}

    static final int SUMMARY_DESCRIPTION_LENGTH = 200;

    public static ClubSummaryResponse toSummary(Club club, ClubRole myRole, MembershipStatus myStatus) {
        return ClubSummaryResponse.builder()
                .id(club.getId())
                .clubCode(club.getClubCode())
                .name(club.getName())
                .description(TextUtils.truncate(club.getDescription(), SUMMARY_DESCRIPTION_LENGTH))
                .visibility(club.getVisibility())
                .avatarUrl(club.getAvatarUrl())
                .memberCount(club.getMemberCount())
                .publishedEventCount(club.getPublishedEventCount())
                .foundedAt(club.getFoundedAt())
                .myRole(myRole)
                .myStatus(myStatus)
                .build();
    }

    public static ClubDetailResponse toDetail(Club club, ClubRole myRole, MembershipStatus myStatus,
                                              UserSummaryResponse leader) {
        return ClubDetailResponse.builder()
                .id(club.getId())
                .clubCode(club.getClubCode())
                .name(club.getName())
                .description(club.getDescription())
                .visibility(club.getVisibility())
                .avatarUrl(club.getAvatarUrl())
                .memberCount(club.getMemberCount())
                .publishedEventCount(club.getPublishedEventCount())
                .foundedAt(club.getFoundedAt())
                .myRole(myRole)
                .myStatus(myStatus)
                .leader(leader)
                .member(myRole != null)
                .build();
    }

    public static ClubMemberResponse toMember(ClubMember member, Map<String, UserSummaryResponse> users) {
        return ClubMemberResponse.builder()
                .memberId(member.getId())
                .user(users.get(member.getUserId()))
                .role(member.getRole())
                .joinedAt(member.getJoinedAt())
                .build();
    }

    public static ClubRequestResponse toRequest(ClubRequest request) {
        return ClubRequestResponse.builder()
                .id(request.getId())
                .name(request.getName())
                .description(request.getDescription())
                .visibility(request.getVisibility())
                .avatarUrl(request.getAvatarUrl())
                .status(request.getStatus())
                .rejectReason(request.getRejectReason())
                .clubId(request.getClubId())
                .reviewedAt(request.getReviewedAt())
                .createdAt(request.getCreatedAt())
                .build();
    }

    public static AdminClubRequestResponse toAdminRequest(ClubRequest request, Map<String, UserSummaryResponse> users,
                                                          int requesterLedClubCount) {
        return AdminClubRequestResponse.builder()
                .id(request.getId())
                .name(request.getName())
                .description(request.getDescription())
                .visibility(request.getVisibility())
                .avatarUrl(request.getAvatarUrl())
                .status(request.getStatus())
                .rejectReason(request.getRejectReason())
                .clubId(request.getClubId())
                .reviewedAt(request.getReviewedAt())
                .createdAt(request.getCreatedAt())
                .requester(users.get(request.getRequesterId()))
                .reviewedBy(request.getReviewedBy() == null ? null : users.get(request.getReviewedBy()))
                .requesterLedClubCount(requesterLedClubCount)
                .build();
    }

    public static JoinRequestResponse toJoinRequest(ClubJoinRequest request, Map<String, UserSummaryResponse> users) {
        return JoinRequestResponse.builder()
                .id(request.getId())
                .clubId(request.getClubId())
                .user(users.get(request.getUserId()))
                .message(request.getMessage())
                .status(request.getStatus())
                .reviewedBy(request.getReviewedBy() == null ? null : users.get(request.getReviewedBy()))
                .reviewedAt(request.getReviewedAt())
                .createdAt(request.getCreatedAt())
                .build();
    }

    public static InvitationResponse toInvitation(ClubInvitation invitation, ClubSummaryResponse club,
                                                  Map<String, UserSummaryResponse> users, LocalDateTime now) {
        return InvitationResponse.builder()
                .id(invitation.getId())
                .club(club)
                .inviter(users.get(invitation.getInviterId()))
                .invitee(users.get(invitation.getInviteeId()))
                .status(invitation.effectiveStatus(now))
                .role(invitation.getRole())
                .expiresAt(invitation.getExpiresAt())
                .respondedAt(invitation.getRespondedAt())
                .createdAt(invitation.getCreatedAt())
                .build();
    }

    public static ClubPostResponse toPost(ClubPost post, Map<String, UserSummaryResponse> authors, boolean editable) {
        return ClubPostResponse.builder()
                .id(post.getId())
                .clubId(post.getClubId())
                .author(authors.get(post.getAuthorId()))
                .title(post.getTitle())
                .content(post.getContent())
                .imageUrl(post.getImageUrl())
                .pinned(post.isPinned())
                .createdAt(post.getCreatedAt())
                .updatedAt(post.getUpdatedAt())
                .editable(editable)
                .build();
    }

    public static ClubScheduleResponse toSchedule(ClubTrainingSchedule schedule, LocalDateTime now) {
        return ClubScheduleResponse.builder()
                .id(schedule.getId())
                .title(schedule.getTitle())
                .dayOfWeek(schedule.getDayOfWeek())
                .startTime(schedule.getStartTime().format(ScheduleUtils.TIME))
                .durationMinutes(schedule.getDurationMinutes())
                .locationName(schedule.getLocationName())
                .latitude(schedule.getLatitude())
                .longitude(schedule.getLongitude())
                .note(schedule.getNote())
                .active(schedule.isActive())
                .nextOccurrenceAt(schedule.isActive()
                        ? ScheduleUtils.nextOccurrence(schedule.getDayOfWeek(), schedule.getStartTime(), now) : null)
                .build();
    }

    public static AdminClubSummaryResponse toAdminSummary(Club club, UserSummaryResponse leader) {
        return AdminClubSummaryResponse.builder()
                .id(club.getId())
                .clubCode(club.getClubCode())
                .name(club.getName())
                .visibility(club.getVisibility())
                .status(club.getStatus())
                .statusReason(club.getStatusReason())
                .memberCount(club.getMemberCount())
                .publishedEventCount(club.getPublishedEventCount())
                .leader(leader)
                .foundedAt(club.getFoundedAt())
                .build();
    }

    public static AdminClubDetailResponse toAdminDetail(Club club, UserSummaryResponse leader, Map<String, Long> roleCounts,
                                                        long pendingJoinRequests, long pendingEvents,
                                                        UserSummaryResponse requester) {
        return AdminClubDetailResponse.builder()
                .id(club.getId())
                .clubCode(club.getClubCode())
                .name(club.getName())
                .visibility(club.getVisibility())
                .status(club.getStatus())
                .statusReason(club.getStatusReason())
                .memberCount(club.getMemberCount())
                .publishedEventCount(club.getPublishedEventCount())
                .leader(leader)
                .foundedAt(club.getFoundedAt())
                .description(club.getDescription())
                .avatarUrl(club.getAvatarUrl())
                .roleCounts(roleCounts)
                .pendingJoinRequestCount(pendingJoinRequests)
                .pendingEventCount(pendingEvents)
                .sourceRequestId(club.getSourceRequestId())
                .requester(requester)
                .deletedAt(club.getDeletedAt())
                .build();
    }
}
