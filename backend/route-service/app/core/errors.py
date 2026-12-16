"""Mã lỗi và handler trả về đúng dạng ApiResponse của các service Java."""
import logging
from enum import Enum

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException as StarletteHTTPException

from app.core.i18n import t
from app.schemas.common import error_body

log = logging.getLogger(__name__)


class ErrorCode(Enum):
    # (mã, HTTP status, khóa i18n)
    VALIDATION_ERROR = (1001, 400, "error.validation")
    UNAUTHENTICATED = (1002, 401, "error.unauthenticated")
    FORBIDDEN = (1003, 403, "error.forbidden")
    NOT_FOUND = (1004, 404, "error.not_found")
    INVALID_INTERNAL_TOKEN = (1007, 401, "error.invalid_internal_token")
    INTERNAL_ERROR = (1999, 500, "error.internal")
    OUT_OF_COVERAGE = (8001, 422, "error.out_of_coverage")
    NO_ROUTE_FOUND = (8002, 422, "error.no_route_found")
    GOAL_OUT_OF_RANGE = (8003, 400, "error.goal_out_of_range")
    BODY_METRICS_REQUIRED = (8004, 409, "error.body_metrics_required")
    SUGGESTION_NOT_FOUND = (8005, 404, "error.suggestion_not_found")
    ROUTE_NOT_FOUND = (8006, 404, "error.route_not_found")
    ROUTE_ALREADY_SELECTED = (8007, 409, "error.route_already_selected")
    GENERATION_BUSY = (8008, 503, "error.generation_busy")
    TRAINING_IN_PROGRESS = (8009, 409, "error.training_in_progress")
    MODEL_NOT_FOUND = (8010, 404, "error.model_not_found")
    NO_PREVIOUS_MODEL = (8011, 409, "error.no_previous_model")

    @property
    def code(self) -> int:
        return self.value[0]

    @property
    def http_status(self) -> int:
        return self.value[1]

    @property
    def message_key(self) -> str:
        return self.value[2]


class AppException(Exception):
    def __init__(self, error: ErrorCode, **params):
        super().__init__(error.name)
        self.error = error
        self.params = params


def _response(error: ErrorCode, message: str | None = None, errors: dict | None = None) -> JSONResponse:
    return JSONResponse(status_code=error.http_status,
                        content=error_body(error.code, message or t(error.message_key), errors))


# pydantic error type -> khóa i18n cho thông báo từng trường
_VALIDATION_KEYS = {
    "missing": "validation.required",
    "uuid_parsing": "validation.uuid",
    "uuid_type": "validation.uuid",
    "float_parsing": "validation.number",
    "float_type": "validation.number",
    "int_parsing": "validation.number",
    "enum": "validation.enum",
    "literal_error": "validation.enum",
    "json_invalid": "validation.json",
    "model_attributes_type": "validation.json",
}


def _field_name(loc: tuple) -> str:
    parts = [str(p) for p in loc if p not in ("body", "query", "path", "header")]
    return ".".join(parts) or "request"


def _field_message(err: dict) -> str:
    kind = err.get("type", "")
    ctx = err.get("ctx") or {}
    if kind in ("greater_than_equal", "less_than_equal", "greater_than", "less_than"):
        limit = ctx.get("ge", ctx.get("le", ctx.get("gt", ctx.get("lt"))))
        return t(f"validation.{kind}", limit=f"{limit:g}" if isinstance(limit, float) else limit)
    if kind == "value_error" and ctx.get("error") is not None and str(ctx["error"]).startswith("i18n:"):
        key, _, raw = str(ctx["error"])[5:].partition("|")
        params = dict(p.split("=", 1) for p in raw.split(",") if "=" in p)
        return t(key, **params)
    key = _VALIDATION_KEYS.get(kind)
    return t(key) if key else err.get("msg", t("validation.invalid"))


def install_handlers(app: FastAPI) -> None:
    @app.exception_handler(AppException)
    async def app_exception(_: Request, exc: AppException):
        return _response(exc.error, t(exc.error.message_key, **exc.params))

    @app.exception_handler(RequestValidationError)
    async def validation_exception(_: Request, exc: RequestValidationError):
        errors = {}
        for err in exc.errors():
            errors.setdefault(_field_name(tuple(err.get("loc", ()))), _field_message(err))
        return _response(ErrorCode.VALIDATION_ERROR, errors=errors)

    @app.exception_handler(StarletteHTTPException)
    async def http_exception(_: Request, exc: StarletteHTTPException):
        mapping = {401: ErrorCode.UNAUTHENTICATED, 403: ErrorCode.FORBIDDEN, 404: ErrorCode.NOT_FOUND}
        error = mapping.get(exc.status_code)
        if error is None:
            if exc.status_code < 500:
                return JSONResponse(status_code=exc.status_code,
                                    content=error_body(ErrorCode.VALIDATION_ERROR.code, t("error.validation")))
            error = ErrorCode.INTERNAL_ERROR
        return _response(error)

    @app.exception_handler(Exception)
    async def unexpected(request: Request, exc: Exception):
        log.exception("Unhandled error on %s %s", request.method, request.url.path)
        return _response(ErrorCode.INTERNAL_ERROR)
