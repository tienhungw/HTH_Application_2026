/** Lỗi backend trả cho một trường của form (ApiError.errors). */
export const fieldError = (error, name) => error?.errors?.[name];
