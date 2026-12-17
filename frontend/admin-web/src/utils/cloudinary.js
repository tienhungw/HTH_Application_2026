/**
 * publicId của ảnh từ URL gốc Cloudinary (giống CloudinaryClient.publicIdFromUrl ở backend): phần sau
 * /image/upload/, bỏ tiền tố phiên bản v123/ và đuôi file. URL không phải ảnh Cloudinary → null.
 * Dùng khi sửa bài: API trả coverUrl nhưng không trả coverPublicId, mà PUT ghi đè cả hai.
 */
export function publicIdFromUrl(url) {
  if (typeof url !== 'string') return null;
  const marker = '/image/upload/';
  const at = url.indexOf(marker);
  if (!/^https:\/\/res\.cloudinary\.com\//.test(url) || at < 0 || url.includes('?')) return null;
  const rest = url.slice(at + marker.length).replace(/^v\d+\//, '');
  const id = rest.replace(/\.[A-Za-z0-9]+$/, '');
  return id || null;
}
