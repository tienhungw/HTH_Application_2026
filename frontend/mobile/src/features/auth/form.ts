import type { FieldValues, Path, UseFormSetError } from 'react-hook-form';
import { ErrorCode, getErrorMessage, isApiError } from '@/lib/errors';

/**
 * Gắn lỗi server vào form:
 * - codeToField: mã lỗi nghiệp vụ → ô (ví dụ 2001 → email, 2002 → phoneNumber, 2013 → confirmPassword), dùng message
 *   server trả.
 * - 1001: fieldErrors {tênTrường: thông báo}; trường có trong form thì gắn vào ô đó.
 * Trả về thông báo chung (hiện dưới form) nếu lỗi không gắn được vào ô nào, null nếu đã gắn.
 */
export function applyServerErrors<T extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<T>,
  fields: readonly Path<T>[],
  codeToField: Partial<Record<number, Path<T>>> = {},
): string | null {
  if (!isApiError(error)) {
    return getErrorMessage(error);
  }
  const target = typeof error.code === 'number' ? codeToField[error.code] : undefined;
  if (target) {
    setError(target, { type: 'server', message: error.message }, { shouldFocus: true });
    return null;
  }
  if (error.code === ErrorCode.VALIDATION_FAILED) {
    let attached = 0;
    for (const [name, message] of Object.entries(error.fieldErrors)) {
      if ((fields as readonly string[]).includes(name)) {
        setError(name as Path<T>, { type: 'server', message }, { shouldFocus: attached === 0 });
        attached += 1;
      }
    }
    if (attached > 0) {
      return null;
    }
  }
  return getErrorMessage(error);
}
