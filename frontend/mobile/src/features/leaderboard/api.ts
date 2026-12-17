import { clubApi } from '@/features/club';
import { vnDateString } from '@/utils/vnTime';

/**
 * Bảng xếp hạng CLB theo kỳ: GET /clubs/{id}/activities/leaderboard (tổng km các buổi đã chia sẻ lên CLB).
 * Một request; không tải toàn bộ thành viên theo từng trang như trước. Server chỉ có kỳ Tuần / Tháng.
 */
export type ClubRankingPeriod = 'WEEK' | 'MONTH';
export type ClubRankingRow = {
  rank: number;
  userId: string;
  name: string;
  avatarUrl?: string | null;
  distanceKm: number;
};

export function podiumOrder<T extends { rank: number }>(rows: T[]) {
  return [2, 1, 3].flatMap((rank) => {
    const row = rows.find((candidate) => candidate.rank === rank);
    return row ? [row] : [];
  });
}

export async function getClubRanking(clubId: string, period: ClubRankingPeriod): Promise<ClubRankingRow[]> {
  const board = await clubApi.activityLeaderboard(clubId, period, vnDateString(Date.now()));
  return (board.entries ?? []).map((entry) => ({
    rank: entry.rank,
    userId: entry.user?.userId ?? '',
    name: entry.user?.displayName ?? '',
    avatarUrl: entry.user?.avatarUrl,
    distanceKm: (entry.distanceMeters ?? 0) / 1000,
  }));
}
