package DoAn2026.SocialService.Enums;

/**
 * Mục đích xin chữ ký upload Cloudinary (POST /social/uploads/signature, POST /admin/social/uploads/signature).
 * Mỗi mục đích có thư mục, định dạng và quyền riêng, giữ như các endpoint cũ.
 */
public enum UploadPurpose {
    // Ảnh / tin nhắn thoại trong chat: thành viên cuộc trò chuyện; cần conversationId, kind
    CHAT_MEDIA,
    // Ảnh minh chứng của phản hồi / báo cáo: thư mục riêng của người gửi
    REPORT_ATTACHMENT,
    // Ảnh bìa bài báo: chỉ admin
    ARTICLE_COVER
}
