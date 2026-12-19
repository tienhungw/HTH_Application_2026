# syntax=docker/dockerfile:1
# Build context: backend/  (docker build -f running-service/Dockerfile backend)

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
# Copy cả backend/ (đã lọc bởi .dockerignore) vì parent pom liệt kê mọi module,
# Maven reactor cần thấy đủ các thư mục module mới chạy được -pl.
COPY . .
# Cache ~/.m2 giữa các lần build để không tải lại dependency
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -pl running-service -am -DskipTests package

FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache curl \
    && addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /build/running-service/target/running-service-1.0.0.jar /app/app.jar
USER app
EXPOSE 8086
ENTRYPOINT ["java","-XX:MaxRAMPercentage=75","-jar","/app/app.jar"]
