-- Mỗi service một database riêng (chỉ chạy lần đầu khi volume postgres-data còn trống)
CREATE DATABASE auth_db;
CREATE DATABASE user_db;
CREATE DATABASE social_db;
CREATE DATABASE club_db;
CREATE DATABASE device_db;
CREATE DATABASE running_db;
CREATE DATABASE route_db;
