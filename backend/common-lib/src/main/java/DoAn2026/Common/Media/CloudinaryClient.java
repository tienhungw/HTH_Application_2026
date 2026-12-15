package DoAn2026.Common.Media;

import DoAn2026.Common.Dto.UploadSignatureResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Exception.ErrorCode;
import DoAn2026.Common.Utils.TransactionUtils;
import com.cloudinary.Cloudinary;
import lombok.extern.slf4j.Slf4j;

import java.net.URI;
import java.time.Clock;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.Executor;
import java.util.regex.Pattern;

/**
 * Cloudinary dùng chung cho User, Social, Club: ký upload (apiSecret không rời server), kiểm tra tệp app đã upload
 * trước khi lưu link (đúng cloud của hệ thống, đúng thư mục đã ký), xóa tệp sau commit.
 * Mỗi service tạo một bean với mã lỗi của mình (chưa cấu hình / tệp không hợp lệ) và executor chạy việc xóa.
 */
@Slf4j
public class CloudinaryClient {

    public static final String RESOURCE_IMAGE = "image";
    // Cloudinary lưu âm thanh dưới loại video
    public static final String RESOURCE_VIDEO = "video";
    public static final String IMAGE_FORMATS = "jpg,jpeg,png,webp";

    private static final String HOST = "res.cloudinary.com";
    private static final int MAX_PUBLIC_ID_LENGTH = 255;
    private static final int MAX_URL_LENGTH = 500;
    // Đoạn phiên bản Cloudinary tự chèn trước publicId, ví dụ v1730000000/
    private static final Pattern VERSION_SEGMENT = Pattern.compile("^v\\d+/");

    private final Cloudinary cloudinary;
    private final CloudinaryProperties properties;
    private final Clock clock;
    private final Executor deleteExecutor;
    private final ErrorCode unavailableError;
    private final ErrorCode invalidMediaError;

    /**
     * @param deleteExecutor   chạy lệnh xóa (gọi HTTP ra ngoài) để không làm chậm request của người dùng
     * @param unavailableError ném khi chưa cấu hình Cloudinary
     * @param invalidMediaError ném khi tệp app gửi lên không thuộc cloud/thư mục hợp lệ
     */
    public CloudinaryClient(Cloudinary cloudinary, CloudinaryProperties properties, Clock clock, Executor deleteExecutor,
                            ErrorCode unavailableError, ErrorCode invalidMediaError) {
        this.cloudinary = cloudinary;
        this.properties = properties;
        this.clock = clock;
        this.deleteExecutor = deleteExecutor;
        this.unavailableError = unavailableError;
        this.invalidMediaError = invalidMediaError;
    }

    /**
     * Client Cloudinary từ khóa cấu hình; thiếu khóa vẫn tạo được (mọi API upload sẽ báo chưa cấu hình).
     */
    public static Cloudinary newCloudinary(CloudinaryProperties properties) {
        Map<String, Object> config = new HashMap<>();
        config.put("cloud_name", properties.getCloudName());
        config.put("api_key", properties.getApiKey());
        config.put("api_secret", properties.getApiSecret());
        config.put("secure", true);
        return new Cloudinary(config);
    }

    public boolean isConfigured() {
        return properties.isConfigured();
    }

    public String cloudName() {
        return properties.getCloudName();
    }

    public void requireConfigured() {
        if (!properties.isConfigured()) {
            log.error("Upload API called but Cloudinary is not configured: set CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, CLOUDINARY_API_SECRET");
            throw new AppException(unavailableError);
        }
    }

    // ---------- Ký upload ----------

    /**
     * Chữ ký upload ảnh vào đúng thư mục, chỉ nhận định dạng ảnh.
     */
    public UploadSignatureResponse sign(String folder) {
        return sign(folder, RESOURCE_IMAGE, IMAGE_FORMATS, Map.of());
    }

    /**
     * @param extraParams tham số ký thêm (ví dụ transformation); app phải gửi đúng các tham số này khi upload
     */
    public UploadSignatureResponse sign(String folder, String resourceType, String allowedFormats,
                                        Map<String, Object> extraParams) {
        return sign(folder, resourceType, allowedFormats, extraParams, UploadSignatureResponse.builder());
    }

    /**
     * Như trên nhưng trả lớp con của service (ví dụ chữ ký media chat, avatar): service đặt sẵn trường riêng trên
     * builder của lớp con, hàm này điền các trường chung rồi dựng.
     */
    public <T extends UploadSignatureResponse> T sign(String folder, String resourceType, String allowedFormats,
                                                      Map<String, Object> extraParams,
                                                      UploadSignatureResponse.UploadSignatureResponseBuilder<T, ?> builder) {
        requireConfigured();
        long timestamp = clock.instant().getEpochSecond();
        Map<String, Object> params = new TreeMap<>(extraParams);
        params.put("folder", folder);
        params.put("timestamp", timestamp);
        params.put("allowed_formats", allowedFormats);
        String signature = cloudinary.apiSignRequest(params, properties.getApiSecret());
        return builder
                .cloudName(properties.getCloudName())
                .apiKey(properties.getApiKey())
                .timestamp(timestamp)
                .signature(signature)
                .folder(folder)
                .allowedFormats(allowedFormats)
                .uploadUrl("https://api.cloudinary.com/v1_1/" + properties.getCloudName() + "/" + resourceType + "/upload")
                .build();
    }

    // ---------- Kiểm tra tệp đã upload ----------

    public void validateImage(String url, String publicId, String requiredFolderPrefix) {
        validateAsset(url, publicId, requiredFolderPrefix, RESOURCE_IMAGE);
    }

    /**
     * Dùng chung cho ảnh và âm thanh (Cloudinary lưu âm thanh dưới loại video).
     */
    public void validateAsset(String url, String publicId, String requiredFolderPrefix, String resourceType) {
        requireConfigured();
        String id = publicId == null ? "" : publicId.trim();
        String link = url == null ? "" : url.trim();
        boolean valid = !id.isEmpty()
                && id.length() <= MAX_PUBLIC_ID_LENGTH
                && id.startsWith(requiredFolderPrefix + "/")
                && link.length() <= MAX_URL_LENGTH
                && isCloudinaryHttps(link)
                && link.contains("/" + properties.getCloudName() + "/" + resourceType + "/upload/")
                && link.contains(id);
        if (!valid) {
            throw new AppException(invalidMediaError);
        }
    }

    /**
     * App chỉ gửi URL (ảnh minh chứng): tách publicId từ phần sau /image/upload/, bỏ v123456/ và đuôi file.
     * URL có biến đổi ảnh (w_200,...) hoặc query bị từ chối: không phải link gốc Cloudinary trả về khi upload.
     */
    public String publicIdFromUrl(String url, String requiredFolderPrefix) {
        requireConfigured();
        String link = url == null ? "" : url.trim();
        String marker = "/" + properties.getCloudName() + "/image/upload/";
        int start = link.indexOf(marker);
        if (start < 0 || link.contains("?") || link.contains("#")) {
            throw new AppException(invalidMediaError);
        }
        String path = VERSION_SEGMENT.matcher(link.substring(start + marker.length())).replaceFirst("");
        int lastSlash = path.lastIndexOf('/');
        int dot = path.lastIndexOf('.');
        String publicId = dot > lastSlash ? path.substring(0, dot) : path;
        validateImage(link, publicId, requiredFolderPrefix);
        return publicId;
    }

    public static boolean isCloudinaryHttps(String url) {
        try {
            URI uri = URI.create(url);
            return "https".equalsIgnoreCase(uri.getScheme()) && HOST.equalsIgnoreCase(uri.getHost());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    // ---------- Xóa ----------

    /**
     * Xóa sau commit: transaction rollback thì tệp vẫn còn được dùng, không được xóa. Không có transaction thì
     * xóa ngay (TransactionUtils).
     */
    public void deleteAfterCommit(Collection<String> publicIds, String resourceType) {
        List<String> ids = publicIds.stream().filter(Objects::nonNull).filter(id -> !id.isBlank()).distinct().toList();
        if (ids.isEmpty()) {
            return;
        }
        TransactionUtils.runAfterCommit(() -> ids.forEach(id -> delete(id, resourceType)));
    }

    public void deleteImagesAfterCommit(Collection<String> publicIds) {
        deleteAfterCommit(publicIds, RESOURCE_IMAGE);
    }

    /**
     * Xóa một ảnh sau commit; publicId null hoặc rỗng (chưa có ảnh) thì bỏ qua. Dùng hàm này thay cho
     * deleteImagesAfterCommit(List.of(x)): List.of(null) ném NullPointerException.
     */
    public void deleteImageAfterCommit(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            return;
        }
        deleteAfterCommit(List.of(publicId), RESOURCE_IMAGE);
    }

    /**
     * Xóa chạy nền trên deleteExecutor. Lỗi chỉ được log: tệp mồ côi trên Cloudinary không ảnh hưởng tới người dùng.
     */
    public void delete(String publicId, String resourceType) {
        if (publicId == null || publicId.isBlank()) {
            return;
        }
        deleteExecutor.execute(() -> destroy(publicId, resourceType));
    }

    private void destroy(String publicId, String resourceType) {
        if (!properties.isConfigured()) {
            log.warn("Cloudinary is not configured, cannot delete {} {}", resourceType, publicId);
            return;
        }
        try {
            Map<?, ?> result = cloudinary.uploader().destroy(publicId, Map.of("resource_type", resourceType, "invalidate", true));
            log.info("Deleted Cloudinary {} {}: {}", resourceType, publicId, result == null ? null : result.get("result"));
        } catch (Exception e) {
            log.warn("Failed to delete Cloudinary {} {}: {}", resourceType, publicId, e.getMessage());
        }
    }
}
