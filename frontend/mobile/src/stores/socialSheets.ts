import { create } from 'zustand';

/**
 * Sheet dùng chung toàn app (giai đoạn 7), mở được từ bất kỳ đâu (bấm thông báo, push, thông báo realtime):
 * - invitationId: popup lời mời chạy C4 (RunInvitationSheet).
 * - friendSos: SOS của bạn bè (FriendSosSheet) — dữ liệu lấy từ chính thông báo FRIEND_SOS (không có API xem SOS người khác).
 * features/notifications ghi vào store này; features/social vẽ sheet (tránh hai feature import lẫn nhau).
 */
export type FriendSosInfo = {
  sosId: string;
  actorId: string | null;
  actorName: string | null;
  actorAvatar: string | null;
  /** Nội dung thông báo (chứa link bản đồ nếu có vị trí). */
  body: string | null;
  createdAt: string | null;
  resolved: boolean;
};

type SocialSheetsState = {
  invitationId: number | null;
  friendSos: FriendSosInfo | null;
  openInvitation: (id: number) => void;
  openFriendSos: (info: FriendSosInfo) => void;
  /** FRIEND_SOS_RESOLVED tới khi đang mở SOS đó → nhãn "Đã an toàn". */
  markSosResolved: (sosId: string) => void;
  closeInvitation: () => void;
  closeFriendSos: () => void;
};

export const useSocialSheets = create<SocialSheetsState>((set, get) => ({
  invitationId: null,
  friendSos: null,
  openInvitation: (invitationId) => set({ invitationId }),
  openFriendSos: (friendSos) => set({ friendSos }),
  markSosResolved: (sosId) => {
    const current = get().friendSos;
    if (current?.sosId === sosId) {
      set({ friendSos: { ...current, resolved: true } });
    }
  },
  closeInvitation: () => set({ invitationId: null }),
  closeFriendSos: () => set({ friendSos: null }),
}));
