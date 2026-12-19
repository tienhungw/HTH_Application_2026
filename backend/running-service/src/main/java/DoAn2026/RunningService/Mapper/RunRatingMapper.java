package DoAn2026.RunningService.Mapper;

import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Dto.Response.RunRatingResponse;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunRating;
import DoAn2026.RunningService.Enums.RunRatingTag;

public final class RunRatingMapper {
    private RunRatingMapper() {}

    public static RunRatingResponse toResponse(RunRating rating, Run run, RunningProperties properties) {
        return RunRatingResponse.builder()
                .runId(rating.getRunId())
                .rating(rating.getRating())
                .tags(rating.getTags().stream().map(RunRatingTag::valueOf).toList())
                .comment(rating.getComment())
                .editableUntil(run.getFinishedAt() == null ? null
                        : run.getFinishedAt().plus(properties.getRating().getEditableFor()))
                .build();
    }
}
