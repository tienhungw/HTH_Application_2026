import { keepPreviousData, useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useSyncExternalStore } from 'react';
import { uploadClubMedia, type ClubMediaPurpose } from '@/lib/upload';
import { clubApi } from './api';
import type { ClubFilter, ClubVisibility, EventBrowseFilter } from './types';

export const clubKeys = {
  all: ['clubs'] as const,
  suggestions: ['clubs', 'suggestions'] as const,
  mine: ['clubs', 'mine'] as const,
  search: (keyword: string, filter: Partial<ClubFilter>, joined?: boolean) =>
    ['clubs', 'search', keyword, filter, joined ?? 'all'] as const,
  detail: (clubId: string) => ['clubs', 'detail', clubId] as const,
  requests: ['clubs', 'requests'] as const,
  invitations: ['clubs', 'invitations'] as const,
  members: (id: string) => ['clubs', id, 'members'] as const,
  joinRequests: (id: string) => ['clubs', id, 'join-requests'] as const,
  clubInvitations: (id: string) => ['clubs', id, 'invitations'] as const,
  posts: (id: string) => ['clubs', id, 'posts'] as const,
  schedules: (id: string) => ['clubs', id, 'schedules'] as const,
  events: (id: string) => ['clubs', id, 'events'] as const,
  activities: (id: string) => ['clubs', id, 'activities'] as const,
  activityBoard: (id: string, period: string, date: string) => ['clubs', id, 'activity-board', period, date] as const,
  event: (clubId: string, eventId: string) => ['clubs', clubId, 'event', eventId] as const,
  eventBoard: (clubId: string, eventId: string) => ['clubs', clubId, 'event', eventId, 'board'] as const,
  eventRuns: (clubId: string, eventId: string) => ['clubs', clubId, 'event', eventId, 'runs'] as const,
  flagged: (clubId: string, eventId: string) => ['clubs', clubId, 'event', eventId, 'flagged'] as const,
};
let clockNow = 0;
let clockTimer: ReturnType<typeof setInterval> | undefined;
const clockListeners = new Set<() => void>();
function subscribeClock(listener: () => void) {
  clockListeners.add(listener);
  if (!clockTimer) {
    clockNow = Date.now();
    listener();
    clockTimer = setInterval(() => {
      clockNow = Date.now();
      clockListeners.forEach((notify) => notify());
    }, 60_000);
  }
  return () => {
    clockListeners.delete(listener);
    if (!clockListeners.size && clockTimer) {
      clearInterval(clockTimer);
      clockTimer = undefined;
    }
  };
}
const getClockSnapshot = () => clockNow;
export function useCurrentTimestamp() {
  return useSyncExternalStore(subscribeClock, getClockSnapshot, getClockSnapshot);
}
const nextPage = <T extends { hasNext?: boolean }>(last: T, _all: T[], page: number) =>
  last.hasNext ? page + 1 : undefined;

export function useClubSuggestions() {
  return useQuery({ queryKey: clubKeys.suggestions, queryFn: clubApi.suggestions });
}
/** CLB của tôi, 20 / trang; keyword lọc ở server (khóa bắt đầu bằng clubKeys.mine để làm mới cả nhóm). */
export function useMyClubs(enabled: boolean, keyword = '') {
  return useInfiniteQuery({
    queryKey: [...clubKeys.mine, keyword] as const,
    queryFn: ({ pageParam }) => clubApi.myClubs(pageParam, keyword || undefined),
    initialPageParam: 0,
    getNextPageParam: nextPage,
    enabled,
  });
}
/** Tìm CLB, 20 / trang. joined = false: chỉ CLB chưa tham gia (server lọc, không lọc trên trang đã tải). */
export function useClubSearch(keyword: string, filter: Partial<ClubFilter>, enabled = true, joined?: boolean) {
  return useInfiniteQuery({
    queryKey: clubKeys.search(keyword, filter, joined),
    queryFn: ({ pageParam }) => clubApi.search(keyword || undefined, filter, pageParam, joined),
    initialPageParam: 0,
    getNextPageParam: nextPage,
    enabled,
  });
}
/**
 * Danh sách CLB theo từng trang (màn CLB có thanh chuyển trang): mỗi lần chỉ lấy đúng 1 trang 20 CLB ở server.
 * mine: GET /clubs/me?keyword; còn lại GET /clubs/search (joined = false: chỉ CLB chưa tham gia).
 * Giữ trang cũ khi đang tải trang mới để lưới không nhấp nháy.
 */
export function useClubPage(
  scope: 'all' | 'mine' | 'notJoined',
  keyword: string,
  filter: Partial<ClubFilter>,
  page: number,
) {
  return useQuery({
    queryKey: ['clubs', 'paged', scope, keyword, scope === 'mine' ? {} : filter, page] as const,
    queryFn: () =>
      scope === 'mine'
        ? clubApi.myClubs(page, keyword || undefined)
        : clubApi.search(keyword || undefined, filter, page, scope === 'notJoined' ? false : undefined),
    placeholderData: keepPreviousData,
  });
}
/** "Xem tất cả" sự kiện: cuộn vô hạn, đổi từ khóa / bộ lọc là truy vấn mới. */
export function useEventBrowse(keyword: string, filter: EventBrowseFilter) {
  return useInfiniteQuery({
    queryKey: ['clubs', 'event-browse', keyword, filter] as const,
    queryFn: ({ pageParam }) => clubApi.browseEvents(keyword, filter, pageParam),
    initialPageParam: 0,
    getNextPageParam: nextPage,
  });
}
export function useClubDetail(id: string) {
  return useQuery({ queryKey: clubKeys.detail(id), queryFn: () => clubApi.detail(id), enabled: !!id });
}
export function useClubRequests(enabled: boolean) {
  return useInfiniteQuery({
    queryKey: clubKeys.requests,
    queryFn: ({ pageParam }) => clubApi.myRequests(pageParam),
    initialPageParam: 0,
    getNextPageParam: nextPage,
    enabled,
  });
}
export function useReceivedInvitations(enabled: boolean) {
  return useInfiniteQuery({
    queryKey: clubKeys.invitations,
    queryFn: ({ pageParam }) => clubApi.receivedInvitations(pageParam),
    initialPageParam: 0,
    getNextPageParam: nextPage,
    enabled,
  });
}
export function useClubMembers(id: string, keyword = '') {
  return useInfiniteQuery({
    queryKey: [...clubKeys.members(id), keyword],
    queryFn: ({ pageParam }) => clubApi.members(id, pageParam, keyword || undefined),
    initialPageParam: 0,
    getNextPageParam: nextPage,
    enabled: !!id,
  });
}
export function useJoinRequests(id: string, enabled: boolean) {
  return useInfiniteQuery({
    queryKey: clubKeys.joinRequests(id),
    queryFn: ({ pageParam }) => clubApi.joinRequests(id, pageParam),
    initialPageParam: 0,
    getNextPageParam: nextPage,
    enabled: !!id && enabled,
  });
}
export function useClubInvitations(id: string, enabled: boolean) {
  return useInfiniteQuery({
    queryKey: clubKeys.clubInvitations(id),
    queryFn: ({ pageParam }) => clubApi.invitations(id, pageParam),
    initialPageParam: 0,
    getNextPageParam: nextPage,
    enabled: !!id && enabled,
  });
}
export function useClubPosts(id: string, enabled = true) {
  return useInfiniteQuery({
    queryKey: clubKeys.posts(id),
    queryFn: ({ pageParam }) => clubApi.posts(id, pageParam),
    initialPageParam: 0,
    getNextPageParam: nextPage,
    enabled: !!id && enabled,
  });
}
export function useClubSchedules(id: string, enabled = true) {
  return useQuery({ queryKey: clubKeys.schedules(id), queryFn: () => clubApi.schedules(id), enabled: !!id && enabled });
}
export function useClubActivities(id: string, enabled = true) {
  return useInfiniteQuery({
    queryKey: clubKeys.activities(id),
    queryFn: ({ pageParam }) => clubApi.activities(id, pageParam),
    initialPageParam: 0,
    getNextPageParam: nextPage,
    enabled: !!id && enabled,
  });
}
export function useClubActivityBoard(id: string, period: 'WEEK' | 'MONTH', date: string, enabled = true) {
  return useQuery({
    queryKey: clubKeys.activityBoard(id, period, date),
    queryFn: () => clubApi.activityLeaderboard(id, period, date),
    enabled: !!id && enabled,
  });
}
export function useClubEvents(id: string, enabled = true) {
  return useInfiniteQuery({
    queryKey: clubKeys.events(id),
    queryFn: ({ pageParam }) => clubApi.events(id, pageParam),
    initialPageParam: 0,
    getNextPageParam: nextPage,
    enabled: !!id && enabled,
  });
}
export function useClubStatistics(id: string, enabled = true) {
  return useQuery({
    queryKey: ['clubs', id, 'statistics'],
    queryFn: () => clubApi.statistics(id),
    enabled: !!id && enabled,
  });
}
export function useClubEvent(id: string, eventId: string) {
  return useQuery({
    queryKey: clubKeys.event(id, eventId),
    queryFn: () => clubApi.event(id, eventId),
    enabled: !!id && !!eventId,
  });
}
export function useHighlights(enabled = true) {
  return useQuery({ queryKey: ['clubs', 'event-highlights'], queryFn: clubApi.highlights, enabled });
}
export function useEventLeaderboard(id: string, eventId: string) {
  return useQuery({
    queryKey: clubKeys.eventBoard(id, eventId),
    queryFn: () => clubApi.leaderboard(id, eventId, 0),
    enabled: !!id && !!eventId,
  });
}
export function useMyEventRuns(id: string, eventId: string, enabled: boolean) {
  return useQuery({
    queryKey: clubKeys.eventRuns(id, eventId),
    queryFn: () => clubApi.myEventRuns(id, eventId),
    enabled: !!id && !!eventId && enabled,
  });
}
export function useFlaggedRuns(id: string, eventId: string, enabled: boolean) {
  return useQuery({
    queryKey: clubKeys.flagged(id, eventId),
    queryFn: () => clubApi.flaggedRuns(id, eventId),
    enabled: !!id && !!eventId && enabled,
  });
}
export function useRunTrack(id: string, eventId: string, runId: string | null) {
  return useQuery({
    queryKey: ['clubs', id, 'event', eventId, 'run-track', runId],
    queryFn: () => clubApi.runTrack(id, eventId, runId as string),
    enabled: !!id && !!eventId && !!runId,
  });
}

function useInvalidateClub(id?: string) {
  const client = useQueryClient();
  return () => {
    void client.invalidateQueries({ queryKey: clubKeys.all });
    if (id) void client.invalidateQueries({ queryKey: ['clubs', id] });
  };
}
export function useClubMutation<T, V>(fn: (variables: V) => Promise<T>, clubId?: string) {
  const invalidate = useInvalidateClub(clubId);
  return useMutation({ mutationFn: fn, onSuccess: invalidate, onSettled: invalidate });
}
export function useClubUpload(purpose: ClubMediaPurpose, clubId?: string) {
  return useMutation({ mutationFn: (uri: string) => uploadClubMedia(purpose, uri, clubId) });
}
export function visibilityFilter(value: 'ALL' | ClubVisibility): ClubVisibility | undefined {
  return value === 'ALL' ? undefined : value;
}
