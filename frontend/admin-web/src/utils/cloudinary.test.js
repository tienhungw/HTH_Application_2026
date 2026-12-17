import { publicIdFromUrl } from './cloudinary';

describe('publicIdFromUrl', () => {
  it('bỏ phiên bản và đuôi file', () => {
    expect(publicIdFromUrl('https://res.cloudinary.com/demo/image/upload/v1712345678/doan2026/articles/2026-12/abc123.jpg'))
      .toBe('doan2026/articles/2026-12/abc123');
  });
  it('không có phiên bản', () => {
    expect(publicIdFromUrl('https://res.cloudinary.com/demo/image/upload/doan2026/articles/x.webp')).toBe('doan2026/articles/x');
  });
  it('không phải ảnh Cloudinary → null', () => {
    expect(publicIdFromUrl('https://example.com/a.jpg')).toBeNull();
    expect(publicIdFromUrl(null)).toBeNull();
    expect(publicIdFromUrl('https://res.cloudinary.com/demo/image/upload/v1/a.jpg?x=1')).toBeNull();
  });
});
