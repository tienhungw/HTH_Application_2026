-- Tài khoản tạo bằng Google/Facebook (auth-service V3__social_login) chưa có số điện thoại: event auth.user-registered
-- và auth.contact-changed có thể mang phoneNumber = null. Bản sao ở đây cho phép NULL theo.
-- App hỏi số điện thoại ở bước onboarding và gọi PUT /api/v1/auth/phone; auth.contact-changed sẽ cập nhật cột này.
ALTER TABLE user_profiles ALTER COLUMN phone_number DROP NOT NULL;
