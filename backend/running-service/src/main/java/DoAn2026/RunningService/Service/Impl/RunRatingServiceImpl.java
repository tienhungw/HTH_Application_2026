package DoAn2026.RunningService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventPublisher;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunRatedPayload;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Dto.Request.RunRatingRequest;
import DoAn2026.RunningService.Dto.Response.RunRatingResponse;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunRating;
import DoAn2026.RunningService.Enums.RunRatingTag;
import DoAn2026.RunningService.Enums.RunStatus;
import DoAn2026.RunningService.Exception.RunningErrorCode;
import DoAn2026.RunningService.Mapper.RunRatingMapper;
import DoAn2026.RunningService.Repository.RunRatingRepository;
import DoAn2026.RunningService.Repository.RunRepository;
import DoAn2026.RunningService.Service.RunRatingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RunRatingServiceImpl implements RunRatingService {

    private final RunRepository runRepository;
    private final RunRatingRepository ratingRepository;
    private final EventPublisher eventPublisher;
    private final RunningProperties properties;
    private final Clock clock;

    @Override
    @Transactional
    public RunRatingResponse rate(String userId, String runId, RunRatingRequest request) {
        Run run = runRepository.findById(runId).filter(r -> r.getUserId().equals(userId))
                .orElseThrow(() -> new AppException(RunningErrorCode.RUN_NOT_FOUND));
        if (run.getStatus() != RunStatus.FINISHED) {
            throw new AppException(RunningErrorCode.RUN_NOT_RATEABLE);
        }
        LocalDateTime now = TimeUtils.now(clock);
        if (now.isAfter(run.getFinishedAt().plus(properties.getRating().getEditableFor()))) {
            throw new AppException(RunningErrorCode.RATING_LOCKED);
        }
        List<String> tags = new ArrayList<>();
        if (request.getTags() != null) {
            for (RunRatingTag tag : new LinkedHashSet<>(request.getTags())) {
                if (tag != null) {
                    tags.add(tag.name());
                }
            }
        }
        String comment = request.getComment() == null || request.getComment().isBlank() ? null : request.getComment().trim();
        RunRating rating = ratingRepository.findById(runId)
                .orElseGet(() -> RunRating.builder().runId(runId).userId(userId).build());
        rating.setRating(request.getRating().shortValue());
        rating.setTags(tags);
        rating.setComment(comment);
        ratingRepository.saveAndFlush(rating);

        // Cả buổi counted = false vẫn gửi: phản hồi về tuyến vẫn hữu ích cho mô hình
        eventPublisher.publishAfterCommit(KafkaTopics.RUN_RATED, userId, RunRatedPayload.builder()
                .runId(runId)
                .userId(userId)
                .routeId(run.getRouteId())
                .routeRequestId(run.getRouteRequestId())
                .rating(request.getRating())
                .tags(tags)
                .completionRatio(run.getCompletionRatio())
                .counted(Boolean.TRUE.equals(run.getCounted()))
                .distanceMeters(Math.round(run.getDistanceM()))
                .ratedAt(now)
                .build());
        return RunRatingMapper.toResponse(rating, run, properties);
    }
}
