import i18n from './i18n';

/**
 * Lỗi API: backend luôn trả {code, message, result, errors, timestamp}; code khác 1000 thành ApiError.
 * message đã được backend dịch theo Accept-Language nên ưu tiên hiển thị thẳng.
 * Mã chung (backend/common-lib CommonErrorCode, SessionErrorCode): 1000 thành công, 1001 lỗi theo trường, 1002 chưa đăng
 * nhập / token hết hạn, 1006 quá nhiều yêu cầu, 2023 phiên bị thay (đăng nhập nơi khác), 3003 chưa onboarding.
 */
export const ErrorCode = {
  SUCCESS: 1000,
  VALIDATION_FAILED: 1001,
  UNAUTHENTICATED: 1002,
  FORBIDDEN: 1003,
  NOT_FOUND: 1004,
  TOO_MANY_REQUESTS: 1006,
  INTERNAL_ERROR: 1999,
  SESSION_REPLACED: 2023,
  /** 403: chưa hoàn thiện thông tin lần đầu (user-service ONBOARDING_REQUIRED). */
  ONBOARDING_REQUIRED: 3003,
} as const;

/** Mã cho lỗi không đến từ backend. */
export type ClientErrorCode = 'NETWORK' | 'TIMEOUT' | 'INVALID_RESPONSE';

export class ApiError extends Error {
  readonly httpStatus: number;
  readonly code: number | ClientErrorCode;
  readonly fieldErrors: Record<string, string>;

  constructor(params: {
    httpStatus: number;
    code: number | ClientErrorCode;
    message: string;
    fieldErrors?: Record<string, string> | null;
  }) {
    super(params.message);
    this.name = 'ApiError';
    this.httpStatus = params.httpStatus;
    this.code = params.code;
    this.fieldErrors = params.fieldErrors ?? {};
  }

  get isNetwork(): boolean {
    return this.code === 'NETWORK' || this.code === 'TIMEOUT';
  }

  get isClientError(): boolean {
    return this.httpStatus >= 400 && this.httpStatus < 500;
  }

  get isServerError(): boolean {
    return this.httpStatus >= 500;
  }
}

export const isApiError = (e: unknown): e is ApiError => e instanceof ApiError;

/** Cách xử lý chung theo loại lỗi (APP_SPEC 1.2). */
export type ErrorKind = 'fields' | 'tooManyRequests' | 'network' | 'server' | 'sessionReplaced' | 'message';

export function errorKind(e: unknown): ErrorKind {
  if (!isApiError(e)) {
    return 'message';
  }
  if (e.code === ErrorCode.SESSION_REPLACED) {
    return 'sessionReplaced';
  }
  if (e.code === ErrorCode.VALIDATION_FAILED && Object.keys(e.fieldErrors).length > 0) {
    return 'fields';
  }
  if (e.code === ErrorCode.TOO_MANY_REQUESTS) {
    return 'tooManyRequests';
  }
  if (e.isNetwork) {
    return 'network';
  }
  if (e.isServerError) {
    return 'server';
  }
  return 'message';
}

/**
 * Câu thông báo cho người dùng: 1006 và mất mạng dùng câu cố định của app; 5xx dùng câu chung nếu server không gửi
 * message; còn lại ưu tiên message server.
 */
export function getErrorMessage(e: unknown): string {
  switch (errorKind(e)) {
    case 'tooManyRequests':
      return i18n.t('errors.tooManyRequests');
    case 'network':
      return i18n.t((e as ApiError).code === 'TIMEOUT' ? 'errors.timeout' : 'errors.network');
    case 'server':
      return (e as ApiError).message || i18n.t('errors.server');
    default:
      if (isApiError(e) && e.message) {
        return e.message;
      }
      return i18n.t('errors.unknown');
  }
}

/** Lỗi theo trường (1001) để gắn vào react-hook-form (setError); không có thì {}. */
export function getFieldErrors(e: unknown): Record<string, string> {
  return isApiError(e) ? e.fieldErrors : {};
}
