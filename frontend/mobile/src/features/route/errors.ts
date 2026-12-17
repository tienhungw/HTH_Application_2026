import i18n from '@/lib/i18n';
import { ErrorCode, getErrorMessage, isApiError } from '@/lib/errors';
import { RouteError } from './types';

/**
 * Lỗi gợi ý tuyến (route-service, ApiResponse như các service Java) → hành động trên E3:
 * - backToGoal: 8001 ngoài vùng bản đồ (nút "Chọn lại điểm"), 8002 không tìm được tuyến, 8003 / 1001 mục tiêu sai;
 * - openHealth: 8004 cần cân nặng → mở E2, lưu xong tự gửi lại;
 * - expired: 8005 lần gợi ý không còn / không phải của mình → xóa requestId, về E1;
 * - retry: 8008 hệ thống bận, mất mạng / timeout (offline = true), lỗi khác.
 */
export type SuggestionErrorAction =
  | { kind: 'backToGoal'; message: string; code: number; changePoint: boolean }
  | { kind: 'openHealth' }
  | { kind: 'expired'; message: string }
  | { kind: 'retry'; message: string; offline: boolean };

export function suggestionErrorAction(e: unknown): SuggestionErrorAction {
  if (!isApiError(e)) {
    return { kind: 'retry', message: getErrorMessage(e), offline: false };
  }
  if (e.isNetwork) {
    return { kind: 'retry', message: i18n.t('route.errors.offline'), offline: true };
  }
  switch (e.code) {
    case RouteError.OUT_OF_COVERAGE:
      return { kind: 'backToGoal', code: e.code, message: i18n.t('route.errors.outOfCoverage'), changePoint: true };
    case RouteError.NO_ROUTE_FOUND:
      return { kind: 'backToGoal', code: e.code, message: i18n.t('route.errors.noRoute'), changePoint: false };
    case RouteError.GOAL_OUT_OF_RANGE:
    case ErrorCode.VALIDATION_FAILED: {
      const fieldMessage = Object.values(e.fieldErrors)[0];
      return {
        kind: 'backToGoal',
        code: e.code,
        message: fieldMessage ?? (e.message || getErrorMessage(e)),
        changePoint: false,
      };
    }
    case RouteError.BODY_METRICS_REQUIRED:
      return { kind: 'openHealth' };
    case RouteError.SUGGESTION_NOT_FOUND:
      return { kind: 'expired', message: e.message || i18n.t('route.errors.expired') };
    case RouteError.GENERATION_BUSY:
      return { kind: 'retry', message: i18n.t('route.errors.busy'), offline: false };
    default:
      return { kind: 'retry', message: getErrorMessage(e), offline: false };
  }
}

/** E4: 8006 tuyến không còn → báo và về E1; lỗi khác → thử lại. */
export function routeDetailError(e: unknown): { notFound: boolean; message: string } {
  if (isApiError(e) && e.code === RouteError.ROUTE_NOT_FOUND) {
    return { notFound: true, message: i18n.t('route.errors.routeNotFound') };
  }
  return {
    notFound: false,
    message: isApiError(e) && e.isNetwork ? i18n.t('route.errors.offline') : getErrorMessage(e),
  };
}
