import { useCallback, useState } from "react";
import { useApiQuery } from "./useApiQuery";

/**
 * Server-side pagination, sorting and filtering state for DataTable (§12, §17).
 * Expects Spring Data style pages: { content, totalElements, number, size }.
 */
export function usePagedQuery(fetchPage, { pageSize = 20, initialSort = null, initialFilters = {} } = {}) {
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(pageSize);
  const [sort, setSort] = useState(initialSort);
  const [filters, setFiltersState] = useState(initialFilters);

  const params = {
    page,
    size,
    ...(sort ? { sort: `${sort.field},${sort.direction}` } : {}),
    ...Object.fromEntries(Object.entries(filters).filter(([, v]) => v !== "" && v !== null && v !== undefined)),
  };
  const key = JSON.stringify(params);
  const query = useApiQuery(() => fetchPage(params), [key]);

  const setFilters = useCallback((next) => {
    setFiltersState(next);
    setPage(0);
  }, []);

  const data = query.data ?? {};
  return {
    rows: data.content ?? [],
    totalElements: data.totalElements ?? 0,
    loading: query.loading,
    error: query.error,
    reload: query.reload,
    page,
    size,
    sort,
    filters,
    setPage,
    setSize: (s) => {
      setSize(s);
      setPage(0);
    },
    setSort,
    setFilters,
  };
}
