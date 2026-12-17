import { authorized } from './httpClient';

export const userService = {
  statistics: () => authorized('/admin/users/statistics'),
  search: (params) => authorized('/admin/users', { params }),
  detail: (userId) => authorized(`/admin/users/${userId}`),
};
