import { appEvents } from '@/lib/events';
import { storage } from '@/lib/storage';
import { useRouteStore } from '@/features/route/store';
import { useChatStore } from '@/features/social/store';
import { queryClient } from '@/lib/query-client';
import { useSession } from './session';

const account = { id: 'acc-1', email: 'an@example.com', profileCompleted: true };
const reset = () => useSession.setState({ status: 'loading', account: null, notice: null });

beforeEach(async () => {
  reset();
  await storage.clearTokens();
});

describe('stores/session', () => {
  it('bắt đầu ở loading', () => {
    expect(useSession.getState().status).toBe('loading');
  });

  it('setTokens: lưu token; đã onboarding → signedIn, chưa → needsOnboarding', async () => {
    await useSession.getState().setTokens({ accessToken: 'a', refreshToken: 'r' }, account, true);
    expect(useSession.getState()).toMatchObject({ status: 'signedIn', account });
    expect(storage.getAccessToken()).toBe('a');

    reset();
    await useSession.getState().setTokens({ accessToken: 'a2', refreshToken: 'r2' }, account, false);
    expect(useSession.getState().status).toBe('needsOnboarding');
  });

  it('needsOnboarding → completeOnboarding → signedIn', async () => {
    await useSession.getState().setTokens({ accessToken: 'a', refreshToken: 'r' }, account, false);
    useSession.getState().completeOnboarding();
    expect(useSession.getState().status).toBe('signedIn');
  });

  it('signOut thủ công: xóa token, signedOut, không có thông báo', async () => {
    await useSession.getState().setTokens({ accessToken: 'a', refreshToken: 'r' }, account, true);
    useRouteStore.getState().setRequest('goal:origin', 'request-1');
    useChatStore.getState().addPending({
      clientMessageId: 'pending-1',
      conversationId: 'conversation-1',
      type: 'TEXT',
      status: 'sending',
      createdAt: '2026-11-23T00:00:00.000Z',
      content: 'private message',
    });
    queryClient.setQueryData(['private-account-data'], { value: 'private' });
    await useSession.getState().signOut();
    expect(useSession.getState()).toMatchObject({ status: 'signedOut', account: null, notice: null });
    expect(storage.getRefreshToken()).toBeNull();
    expect(useRouteStore.getState()).toMatchObject({ key: null, requestId: null });
    expect(useChatStore.getState()).toMatchObject({ pending: {}, activeConversationId: null });
    expect(queryClient.getQueryData(['private-account-data'])).toBeUndefined();
  });

  it('sự kiện sessionReplaced → signedOut kèm notice "replaced" (để hiện Dialog); clearNotice xóa', async () => {
    await useSession.getState().setTokens({ accessToken: 'a', refreshToken: 'r' }, account, true);
    appEvents.emit('sessionReplaced');
    await new Promise((r) => setTimeout(r, 0));
    expect(useSession.getState()).toMatchObject({ status: 'signedOut', notice: 'replaced' });
    useSession.getState().clearNotice();
    expect(useSession.getState().notice).toBeNull();
  });

  it('sự kiện sessionExpired → signedOut kèm notice "expired"', async () => {
    await useSession.getState().setTokens({ accessToken: 'a', refreshToken: 'r' }, account, true);
    appEvents.emit('sessionExpired');
    await new Promise((r) => setTimeout(r, 0));
    expect(useSession.getState()).toMatchObject({ status: 'signedOut', notice: 'expired' });
  });
});
