import { useQuery } from '@tanstack/react-query';
import { getClubRanking, type ClubRankingPeriod } from './api';

export function useClubRanking(clubId: string, period: ClubRankingPeriod) {
  return useQuery({
    queryKey: ['clubs', clubId, 'activity-ranking', period],
    queryFn: () => getClubRanking(clubId, period),
    enabled: !!clubId,
  });
}
