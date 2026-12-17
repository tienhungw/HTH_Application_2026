// Những gì route (src/app) và feature khác được dùng từ feature này
export { NotificationsScreen } from './screens/NotificationsScreen';
// Kết nối /ws/social dùng chung (đặt ở src/app/_layout.tsx); giai đoạn 7 đăng ký thêm kênh bằng useSocialSubscription
export { SocialSocketProvider, useSocialPublish, useSocialSubscription, NOTIFICATIONS_QUEUE } from './socket';
export { useChatUnreadCount, useUnreadCount, notificationKeys, navigateToTarget } from './hooks';
export { groupOf, resolveNotificationTarget, type NotificationGroup, type NotificationTarget } from './routing';
export type { AppNotification, RealtimeNotificationEvent } from './types';
