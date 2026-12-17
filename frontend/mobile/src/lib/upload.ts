import { api } from './api-client';
/**
 * Upload ảnh thẳng lên Cloudinary (APP_SPEC 1.5): tệp không đi qua server.
 * 1. Feature xin chữ ký từ API nghiệp vụ (ví dụ POST /users/me/avatar/signature).
 * 2. uploadToCloudinary: POST multipart tới signature.uploadUrl với đúng các tham số server đã ký (folder, timestamp,
 *    allowed_formats, transformation nếu có). Chỉ file này biết định dạng request của Cloudinary.
 * 3. Feature gửi publicId + secureUrl về API nghiệp vụ (ví dụ PUT /users/me/avatar).
 * Dùng fetch (không phải axios): request không tới backend, không kèm token.
 */
export type UploadSignature = {
  uploadUrl?: string;
  apiKey?: string;
  timestamp?: number;
  signature?: string;
  folder?: string;
  allowedFormats?: string;
  /** Avatar: phép biến đổi server đã ký (tự cắt ảnh), phải gửi đúng giá trị. */
  transformation?: string;
};

export type UploadedFile = { publicId: string; secureUrl: string };

export type LocalFile = { uri: string; mimeType?: string | null; fileName?: string | null };

export class UploadError extends Error {
  constructor(message: string) {
    super(message);
    this.name = 'UploadError';
  }
}

/** Tham số form gửi Cloudinary, theo đúng các trường server đã ký (không thêm, không bớt). */
export function buildUploadFields(sig: UploadSignature): Record<string, string> {
  if (!sig.uploadUrl || !sig.apiKey || !sig.signature || sig.timestamp === undefined) {
    throw new UploadError('Chữ ký upload không đầy đủ');
  }
  const fields: Record<string, string> = {
    api_key: sig.apiKey,
    timestamp: String(sig.timestamp),
    signature: sig.signature,
  };
  if (sig.folder) {
    fields.folder = sig.folder;
  }
  if (sig.allowedFormats) {
    fields.allowed_formats = sig.allowedFormats;
  }
  if (sig.transformation) {
    fields.transformation = sig.transformation;
  }
  return fields;
}

type CloudinaryResponse = { public_id?: string; secure_url?: string; error?: { message?: string } } | null;

const UPLOAD_TIMEOUT_MS = 60_000;

/**
 * Gửi multipart bằng XMLHttpRequest. fetch mặc định của Expo SDK 58 (expo/fetch) không nhận phần tệp dạng
 * {uri, type, name} của React Native ("Unsupported FormDataPart implementation"); XHR của React Native thì nhận.
 */
export function postMultipart(
  url: string,
  form: FormData,
  timeoutMs = UPLOAD_TIMEOUT_MS,
): Promise<{ status: number; body: CloudinaryResponse }> {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open('POST', url);
    xhr.timeout = timeoutMs;
    xhr.onload = () => {
      let body: CloudinaryResponse = null;
      try {
        body = JSON.parse(xhr.responseText) as CloudinaryResponse;
      } catch {
        body = null;
      }
      resolve({ status: xhr.status, body });
    };
    xhr.onerror = () => reject(new UploadError('Không kết nối được máy chủ ảnh'));
    xhr.ontimeout = () => reject(new UploadError('Tải ảnh lên quá thời gian'));
    xhr.send(form);
  });
}

export async function uploadToCloudinary(sig: UploadSignature, file: LocalFile): Promise<UploadedFile> {
  const fields = buildUploadFields(sig);
  const form = new FormData();
  Object.entries(fields).forEach(([key, value]) => form.append(key, value));
  const mimeType = file.mimeType ?? 'image/jpeg';
  const name = file.fileName ?? `upload.${mimeType.split('/')[1] ?? 'jpg'}`;
  // React Native nhận {uri, type, name} làm tệp trong multipart (chỉ qua XHR, xem postMultipart)
  form.append('file', { uri: file.uri, type: mimeType, name } as unknown as Blob);

  const { status, body } = await postMultipart(sig.uploadUrl as string, form);
  if (status < 200 || status >= 300 || !body?.public_id || !body.secure_url) {
    throw new UploadError(body?.error?.message ?? `Upload thất bại (${status})`);
  }
  return { publicId: body.public_id, secureUrl: body.secure_url };
}

/** Chữ ký media chat (MediaUploadSignatureResponse): thêm resourceType (image / video) và giới hạn dung lượng. */
export type ChatMediaKind = 'IMAGE' | 'VOICE';
type ChatMediaSignature = UploadSignature & { resourceType?: string; maxFileSizeBytes?: number };

const CHAT_MIME: Record<ChatMediaKind, { type: string; ext: string }> = {
  IMAGE: { type: 'image/jpeg', ext: 'jpg' },
  VOICE: { type: 'audio/m4a', ext: 'm4a' },
};

/**
 * Ảnh / tin nhắn thoại trong chat (APP_SPEC 1.5): POST /social/uploads/signature {purpose: CHAT_MEDIA, conversationId,
 * kind} → upload thẳng Cloudinary → trả publicId + secureUrl để gửi tin {type, mediaPublicId, mediaUrl}.
 */
export async function uploadChatMedia(
  conversationId: string,
  kind: ChatMediaKind,
  uri: string,
  mimeType?: string | null,
): Promise<UploadedFile> {
  const signature = await api.post<ChatMediaSignature>('/api/v1/social/uploads/signature', {
    purpose: 'CHAT_MEDIA',
    conversationId,
    kind,
  });
  const mime = CHAT_MIME[kind];
  return uploadToCloudinary(signature, { uri, mimeType: mimeType ?? mime.type, fileName: `chat.${mime.ext}` });
}

export type ClubMediaPurpose = 'CLUB_REQUEST_AVATAR' | 'CLUB_AVATAR' | 'EVENT_COVER' | 'POST_IMAGE';
type ClubMediaSignature = UploadSignature & { clubId?: string };

/** CLB (APP_SPEC 1.5): POST /clubs/uploads/signature {purpose, clubId?}, sau đó upload thẳng Cloudinary. */
export async function uploadClubMedia(purpose: ClubMediaPurpose, uri: string, clubId?: string): Promise<UploadedFile> {
  const signature = await api.post<ClubMediaSignature>('/api/v1/clubs/uploads/signature', {
    purpose,
    ...(purpose !== 'CLUB_REQUEST_AVATAR' && clubId ? { clubId } : {}),
  });
  return uploadToCloudinary(signature, { uri, mimeType: 'image/jpeg', fileName: 'club.jpg' });
}
