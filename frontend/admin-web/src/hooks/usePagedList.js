import { useState } from 'react';
import { PAGE_SIZE } from '../components/config/apiConfig';
import { useApi } from './useApi';

/** Danh sách phân trang ở server: bộ lọc đổi → về trang đầu. fetcher nhận {…filters, page, size}. */
export function usePagedList(fetcher, initialFilters, size = PAGE_SIZE) {
  const [filters, setFilters] = useState(initialFilters);
  const [page, setPage] = useState(0);
  const result = useApi(() => fetcher({ ...filters, page, size }), [filters, page, size]);
  const setFilter = (patch) => {
    setFilters((f) => ({ ...f, ...patch }));
    setPage(0);
  };
  return { ...result, filters, setFilter, page, setPage };
}
