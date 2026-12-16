"""Lấy service đã tạo trong lifespan (app.state)."""
from fastapi import Request

from app.services.suggestion_service import SuggestionService
from app.services.weather_service import WeatherService


def suggestion_service(request: Request) -> SuggestionService:
    return request.app.state.suggestion_service


def weather_service(request: Request) -> WeatherService:
    return request.app.state.weather_service
