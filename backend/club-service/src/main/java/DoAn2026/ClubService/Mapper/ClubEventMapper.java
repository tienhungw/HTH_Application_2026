package DoAn2026.ClubService.Mapper;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Dto.Response.AdminClubEventResponse;
import DoAn2026.ClubService.Dto.Response.ClubEventResponse;
import DoAn2026.ClubService.Dto.Response.EventRunResponse;
import DoAn2026.ClubService.Dto.Response.FlaggedEventRunResponse;
import DoAn2026.ClubService.Dto.Response.LeaderboardEntryResponse;
import DoAn2026.ClubService.Dto.Response.MyClubEventResponse;
import DoAn2026.ClubService.Entity.ClubEvent;
import DoAn2026.ClubService.Entity.ClubEventRun;
import DoAn2026.ClubService.Enums.ClubStatus;
import DoAn2026.ClubService.Repository.ClubEventParticipantRepository.LeaderboardRow;
import DoAn2026.Common.Dto.UserSummaryResponse;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Entity / dòng native query -> DTO của sự kiện và bảng xếp hạng.
 */
public final class ClubEventMapper {
    private ClubEventMapper() {}

    public static ClubEventResponse toResponse(ClubEvent event, String clubName, Map<String, UserSummaryResponse> users,
                                               boolean joined, LocalDateTime now) {
        return ClubEventResponse.builder()
                .id(event.getId())
                .clubId(event.getClubId())
                .clubName(clubName)
                .name(event.getName())
                .description(event.getDescription())
                .coverUrl(event.getCoverUrl())
                .type(event.getType())
                .targetDistanceMeters(event.getTargetDistanceMeters())
                .startAt(event.getStartAt())
                .endAt(event.getEndAt())
                .maxParticipants(event.getMaxParticipants())
                .participantCount(event.getParticipantCount())
                .status(event.getStatus())
                .phase(event.phase(now))
                .statusReason(event.getStatusReason())
                .creator(users.get(event.getCreatorId()))
                .reviewedBy(event.getReviewedBy() == null ? null : users.get(event.getReviewedBy()))
                .publishedAt(event.getPublishedAt())
                .pausedAt(event.getPausedAt())
                .joined(joined)
                .createdAt(event.getCreatedAt())
                .build();
    }

    // Thêm thành tích của mình vào response chung của sự kiện
    public static MyClubEventResponse toMine(ClubEventResponse base, LeaderboardRow mine) {
        return MyClubEventResponse.builder()
                .id(base.getId())
                .clubId(base.getClubId())
                .clubName(base.getClubName())
                .name(base.getName())
                .description(base.getDescription())
                .coverUrl(base.getCoverUrl())
                .type(base.getType())
                .targetDistanceMeters(base.getTargetDistanceMeters())
                .startAt(base.getStartAt())
                .endAt(base.getEndAt())
                .maxParticipants(base.getMaxParticipants())
                .participantCount(base.getParticipantCount())
                .status(base.getStatus())
                .phase(base.getPhase())
                .statusReason(base.getStatusReason())
                .creator(base.getCreator())
                .reviewedBy(base.getReviewedBy())
                .publishedAt(base.getPublishedAt())
                .pausedAt(base.getPausedAt())
                .joined(base.isJoined())
                .createdAt(base.getCreatedAt())
                .myRank(mine == null ? null : toInteger(mine.getRank()))
                .myTotalDistanceMeters(mine == null ? 0 : toLong(mine.getTotalDistanceMeters()))
                .myBestTimeSeconds(mine == null ? null : toInteger(mine.getBestTimeSeconds()))
                .build();
    }

    // Thêm trạng thái CLB vào response chung của sự kiện (trang quản trị)
    public static AdminClubEventResponse toAdmin(ClubEventResponse base, ClubStatus clubStatus) {
        return AdminClubEventResponse.builder()
                .id(base.getId())
                .clubId(base.getClubId())
                .clubName(base.getClubName())
                .name(base.getName())
                .description(base.getDescription())
                .coverUrl(base.getCoverUrl())
                .type(base.getType())
                .targetDistanceMeters(base.getTargetDistanceMeters())
                .startAt(base.getStartAt())
                .endAt(base.getEndAt())
                .maxParticipants(base.getMaxParticipants())
                .participantCount(base.getParticipantCount())
                .status(base.getStatus())
                .phase(base.getPhase())
                .statusReason(base.getStatusReason())
                .creator(base.getCreator())
                .reviewedBy(base.getReviewedBy())
                .publishedAt(base.getPublishedAt())
                .pausedAt(base.getPausedAt())
                .joined(base.isJoined())
                .createdAt(base.getCreatedAt())
                .clubStatus(clubStatus)
                .build();
    }

    public static LeaderboardEntryResponse toEntry(LeaderboardRow row, Map<String, UserSummaryResponse> users) {
        return LeaderboardEntryResponse.builder()
                .rank(toInteger(row.getRank()))
                .user(users.get(toId(row.getUserId())))
                .totalDistanceMeters(toLong(row.getTotalDistanceMeters()))
                .runCount((int) toLong(row.getRunCount()))
                .bestTimeSeconds(toInteger(row.getBestTimeSeconds()))
                .achievedAt(toInstant(row.getAchievedAt()))
                .build();
    }

    public static EventRunResponse toRun(ClubEventRun run) {
        return EventRunResponse.builder()
                .runId(run.getRunId())
                .distanceMeters(run.getDistanceMeters())
                .durationSeconds(run.getDurationSeconds())
                .estimatedSeconds(run.getEstimatedSeconds())
                .startedAt(run.getStartedAt())
                .endedAt(run.getEndedAt())
                .integrityStatus(run.getIntegrityStatus())
                .flagged(run.isFlagged())
                .counted(run.isCounted())
                .build();
    }

    public static FlaggedEventRunResponse toFlagged(ClubEventRun run, UserSummaryResponse user) {
        return FlaggedEventRunResponse.builder()
                .runId(run.getRunId())
                .user(user)
                .distanceMeters(run.getDistanceMeters())
                .durationSeconds(run.getDurationSeconds())
                .startedAt(run.getStartedAt())
                .endedAt(run.getEndedAt())
                .integrityStatus(run.getIntegrityStatus())
                .integrityReasons(run.integrityReasonList())
                .reviewDecision(run.getReviewDecision())
                .reviewedBy(run.getReviewedBy())
                .reviewedAt(run.getReviewedAt())
                .reviewNote(run.getReviewNote())
                .counted(run.isCounted())
                .build();
    }

    // ---------- Đổi kiểu cột của native query (driver trả nhiều kiểu tùy phiên bản) ----------

    // Cột ID chuỗi (VARCHAR) của native query
    public static String toId(Object value) {
        return value == null ? null : value.toString();
    }

    public static long toLong(Object value) {
        if (value == null) {
            return 0;
        }
        return value instanceof Number number ? number.longValue() : new BigDecimal(value.toString()).longValue();
    }

    public static Integer toInteger(Object value) {
        return value == null ? null : (int) toLong(value);
    }

    // Cột thời gian của truy vấn native: driver có thể trả Instant / OffsetDateTime / Timestamp / LocalDateTime
    public static LocalDateTime toInstant(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime time) {
            return time;
        }
        if (value instanceof java.time.Instant instant) {
            return TimeUtils.fromInstant(instant);
        }
        if (value instanceof OffsetDateTime odt) {
            return TimeUtils.fromInstant(odt.toInstant());
        }
        if (value instanceof Timestamp ts) {
            return TimeUtils.fromInstant(ts.toInstant());
        }
        return TimeUtils.parse(value.toString());
    }
}
