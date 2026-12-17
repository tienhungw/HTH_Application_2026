import { authorized } from './httpClient';

export const runService = {
  statistics: () => authorized('/admin/runs/statistics'),
  flagged: (params) => authorized('/admin/runs/flagged', { params }),
  detail: (runId) => authorized(`/admin/runs/${runId}`),
  /** decision = CLEARED (bỏ cờ) | CONFIRMED_CHEAT (loại khỏi bảng xếp hạng, trừ quãng đường). */
  review: (runId, decision, note) => authorized(`/admin/runs/${runId}/integrity`, { method: 'PATCH', body: { decision, note } }),
};
