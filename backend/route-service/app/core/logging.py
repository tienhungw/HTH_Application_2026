"""Cấu hình log. httpx ghi URL đầy đủ (có appid của OpenWeather) ở INFO nên hạ xuống WARNING."""
import logging
import os


def setup_logging() -> None:
    logging.basicConfig(
        level=os.getenv("LOG_LEVEL", "INFO").upper(),
        format="%(asctime)s %(levelname)-5s [%(processName)s] %(name)s - %(message)s",
    )
    for noisy in ("httpx", "httpcore"):
        logging.getLogger(noisy).setLevel(logging.WARNING)
