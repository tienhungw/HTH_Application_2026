"""Khung ApiResponse giống common-lib của các service Java."""
from datetime import datetime, timezone
from typing import Any, Generic, Optional, TypeVar

from fastapi.responses import JSONResponse
from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel

T = TypeVar("T")
SUCCESS_CODE = 1000


def utc_now() -> datetime:
    return datetime.now(timezone.utc)


def iso_utc(value: datetime | None) -> str | None:
    """ISO-8601 UTC có hậu tố Z, mili giây."""
    if value is None:
        return None
    if value.tzinfo is None:
        value = value.replace(tzinfo=timezone.utc)
    return value.astimezone(timezone.utc).isoformat(timespec="milliseconds").replace("+00:00", "Z")


class CamelModel(BaseModel):
    """JSON dùng camelCase như các service Java."""
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)


class ApiResponse(BaseModel, Generic[T]):
    code: int = SUCCESS_CODE
    message: str
    result: Optional[T] = None
    errors: Optional[dict[str, str]] = Field(default=None, description="Chỉ có khi lỗi validation")
    timestamp: str = Field(default_factory=lambda: iso_utc(utc_now()))

    model_config = ConfigDict(json_schema_extra={"description": "Dạng trả về chung của mọi API"})


def success(result: Any, message: str, status_code: int = 200) -> JSONResponse:
    """Trả thẳng JSONResponse: giữ các trường null trong result nhưng bỏ errors (như @JsonInclude NON_NULL)."""
    return JSONResponse(status_code=status_code, content={
        "code": SUCCESS_CODE, "message": message, "result": result, "timestamp": iso_utc(utc_now())})


def error_body(code: int, message: str, errors: dict | None = None) -> dict:
    body = {"code": code, "message": message, "result": None}
    if errors:
        body["errors"] = errors
    body["timestamp"] = iso_utc(utc_now())
    return body
