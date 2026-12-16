"""Xác thực: Gateway đã kiểm JWT và gắn X-User-Id / X-User-Role; API nội bộ dùng X-Internal-Token."""
import hmac
import uuid
from dataclasses import dataclass

from fastapi import Header

from app.core.config import get_settings
from app.core.errors import AppException, ErrorCode

ROLES = ("USER", "ADMIN")


@dataclass(frozen=True)
class CurrentUser:
    user_id: uuid.UUID
    role: str

    @property
    def is_admin(self) -> bool:
        return self.role == "ADMIN"


def current_user(x_user_id: str | None = Header(default=None, include_in_schema=False),
                 x_user_role: str | None = Header(default=None, include_in_schema=False)) -> CurrentUser:
    if not x_user_id or not x_user_role or x_user_role.upper() not in ROLES:
        raise AppException(ErrorCode.UNAUTHENTICATED)
    try:
        user_id = uuid.UUID(x_user_id)
    except ValueError:
        raise AppException(ErrorCode.UNAUTHENTICATED) from None
    return CurrentUser(user_id, x_user_role.upper())


def admin_user(x_user_id: str | None = Header(default=None, include_in_schema=False),
               x_user_role: str | None = Header(default=None, include_in_schema=False)) -> CurrentUser:
    """Chỉ admin (X-User-Role = ADMIN do Gateway gắn); người dùng thường nhận 1003."""
    user = current_user(x_user_id, x_user_role)
    if not user.is_admin:
        raise AppException(ErrorCode.FORBIDDEN)
    return user


def internal_token(x_internal_token: str | None = Header(default=None, include_in_schema=False)) -> None:
    expected = get_settings().internal_api_token
    if not x_internal_token or not hmac.compare_digest(x_internal_token.encode(), expected.encode()):
        raise AppException(ErrorCode.INVALID_INTERNAL_TOKEN)
