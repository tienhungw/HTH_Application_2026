import { authorized } from './httpClient';

/** Bài báo trang chủ (social-service): soạn, đăng / gỡ, nổi bật, xóa; ảnh bìa upload thẳng lên Cloudinary. */
export const articleService = {
  search: (params) => authorized('/admin/articles', { params }),
  detail: (id) => authorized(`/admin/articles/${id}`),
  create: (body) => authorized('/admin/articles', { method: 'POST', body }),
  update: (id, body) => authorized(`/admin/articles/${id}`, { method: 'PUT', body }),
  /** status = PUBLISHED | DRAFT (gỡ đăng, đồng thời bỏ nổi bật). */
  changeStatus: (id, status) => authorized(`/admin/articles/${id}/status`, { method: 'PATCH', body: { status } }),
  setFeatured: (id, featured, featuredOrder) => authorized(`/admin/articles/${id}/featured`, { method: 'PATCH', body: { featured, featuredOrder } }),
  remove: (id) => authorized(`/admin/articles/${id}`, { method: 'DELETE' }),
  coverSignature: () => authorized('/admin/social/uploads/signature', { method: 'POST', body: { purpose: 'ARTICLE_COVER' } }),
};
