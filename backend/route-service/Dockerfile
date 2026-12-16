# 3.12: xgboost 3.4.1, numpy 2.5, networkx 3.7 (phiên bản nhóm dùng để huấn luyện) không có bản cho 3.11
FROM python:3.12-slim

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    PIP_NO_CACHE_DIR=1

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl libexpat1 \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY requirements.txt .
RUN pip install -r requirements.txt

COPY app ./app
COPY gen_road ./gen_road
COPY database ./database
COPY feature_extraction ./feature_extraction
COPY environment_pipeline ./environment_pipeline
# Bộ xếp hạng của nhóm: Fuzzy, XGBoost core_B, cấu hình đã đóng băng, dữ liệu khảo sát để huấn luyện lại
COPY fuzzy ./fuzzy
COPY ranking ./ranking
COPY config ./config
COPY migrations ./migrations
COPY scripts ./scripts
COPY i18n ./i18n

# /app/models có sẵn và thuộc user route: volume route-models gắn vào sẽ nhận quyền này
RUN useradd --system --uid 10087 route && mkdir -p /app/models && chown -R route /app
USER route

EXPOSE 8087
# Một worker uvicorn: đồ thị nằm trong RAM, việc tính toán nặng chạy ở process pool riêng
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8087", "--workers", "1"]
