import { ApiError } from './httpClient';

/**
 * Upload ảnh lên Cloudinary bằng chữ ký server cấp: gửi đúng các trường đã ký (không thêm, không bớt).
 * Trả { publicId, secureUrl }.
 */
export async function uploadSigned(signature, file) {
  if (!signature?.uploadUrl || !signature.apiKey || !signature.signature || signature.timestamp === undefined) {
    throw new ApiError('Chữ ký upload không đầy đủ');
  }
  const form = new FormData();
  form.append('file', file);
  form.append('api_key', signature.apiKey);
  form.append('timestamp', String(signature.timestamp));
  form.append('signature', signature.signature);
  if (signature.folder) form.append('folder', signature.folder);
  if (signature.allowedFormats) form.append('allowed_formats', signature.allowedFormats);
  if (signature.transformation) form.append('transformation', signature.transformation);
  let res;
  try {
    res = await fetch(signature.uploadUrl, { method: 'POST', body: form });
  } catch {
    throw new ApiError('Không kết nối được Cloudinary');
  }
  const json = await res.json().catch(() => null);
  if (!res.ok || !json?.public_id || !json?.secure_url) {
    throw new ApiError(`Upload ảnh thất bại${json?.error?.message ? `: ${json.error.message}` : ''}`);
  }
  return { publicId: json.public_id, secureUrl: json.secure_url };
}
