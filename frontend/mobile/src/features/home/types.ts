import type { components as ClubApi } from '@/types/api/club';
import type { components as RunningApi } from '@/types/api/running';

/** DTO running-service (HomeSummaryResponse, LastRunResponse) và club-service (ClubEventResponse). */
export type HomeSummary = RunningApi['schemas']['HomeSummaryResponse'];
export type LastRun = RunningApi['schemas']['LastRunResponse'];
export type ClubEvent = ClubApi['schemas']['ClubEventResponse'];
