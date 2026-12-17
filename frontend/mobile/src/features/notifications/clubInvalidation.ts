import type { QueryClient } from '@tanstack/react-query';
import type { AppNotification } from './types';

const CLUB_QUERY_KEY = ['clubs'] as const;
const HOME_EVENT_HIGHLIGHTS_QUERY_KEY = ['home', 'highlights'] as const;

export function invalidateClubQueriesForNotification(client: QueryClient, notification: AppNotification) {
  const type = notification.type ?? '';
  if (!type.startsWith('CLUB_')) return;
  void client.invalidateQueries({ queryKey: CLUB_QUERY_KEY });
  if (type.startsWith('CLUB_EVENT_')) {
    void client.invalidateQueries({ queryKey: HOME_EVENT_HIGHLIGHTS_QUERY_KEY });
  }
}
