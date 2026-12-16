# syntax=docker/dockerfile:1
# Build context: backend/  (docker build -f auth-service/Dockerfile backend)

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
# Copy cả backend/ (đã lọc bởi .dockerignore) vì parent pom liệt kê mọi module,
# Maven reactor cần thấy đủ các thư mục module mới chạy được -pl.
COPY . .
# Cache ~/.m2 giữa các lần build để không tải lại dependency
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -pl auth-service -am -DskipTests package

FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache curl \
    && addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /build/auth-service/target/auth-service-1.0.0.jar /app/app.jar
USER app
EXPOSE 8081
ENTRYPOINT ["java","-XX:MaxRAMPercentage=75","-jar","/app/app.jar"]
