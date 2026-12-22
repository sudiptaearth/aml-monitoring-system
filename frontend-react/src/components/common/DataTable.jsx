import { EmptyState, ErrorState, LoadingState } from "./StateViews";

/**
 * Server-driven table (§12): the parent owns page/sort/filter state (see
 * usePagedQuery) and passes the current page of rows. The table never sorts or
 * slices locally, so it works the same for 20 rows or 2 million.
 *
 * columns: [{ key, header, render?(row), sortable?, align? }]
 */
export function DataTable({
  caption,
  columns,
  rows,
  rowKey,
  loading = false,
  error = null,
  onRetry,
  emptyMessage = "No records match the current filters.",
  page = 0,
  size = 20,
  totalElements = 0,
  pageSizeOptions = [10, 20, 50, 100],
  onPageChange,
  onSizeChange,
  sort,
  onSortChange,
  onRowClick,
}) {
  const totalPages = Math.max(1, Math.ceil(totalElements / size));
  const from = totalElements === 0 ? 0 : page * size + 1;
  const to = Math.min(totalElements, (page + 1) * size);

  function toggleSort(field) {
    if (!onSortChange) return;
    if (sort?.field !== field) onSortChange({ field, direction: "asc" });
    else if (sort.direction === "asc") onSortChange({ field, direction: "desc" });
    else onSortChange(null);
  }

  function ariaSort(col) {
    if (!col.sortable) return undefined;
    if (sort?.field !== col.key) return "none";
    return sort.direction === "asc" ? "ascending" : "descending";
  }

  return (
    <div className="datatable">
      <div className="datatable__scroll">
        <table className="table" aria-busy={loading}>
          {caption && <caption className="sr-only">{caption}</caption>}
          <thead>
            <tr>
              {columns.map((col) => (
                <th key={col.key} scope="col" aria-sort={ariaSort(col)} className={col.align ? `align-${col.align}` : ""}>
                  {col.sortable && onSortChange ? (
                    <button type="button" className="th-sort" onClick={() => toggleSort(col.key)}>
                      {col.header}
                      <span aria-hidden="true" className="th-sort__icon">
                        {sort?.field === col.key ? (sort.direction === "asc" ? "▲" : "▼") : "↕"}
                      </span>
                    </button>
                  ) : (
                    col.header
                  )}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {!loading &&
              !error &&
              rows.map((row) => (
                <tr
                  key={rowKey(row)}
                  className={onRowClick ? "is-clickable" : undefined}
                  onClick={onRowClick ? () => onRowClick(row) : undefined}
                  onKeyDown={
                    onRowClick
                      ? (e) => {
                          if (e.key === "Enter") onRowClick(row);
                        }
                      : undefined
                  }
                  tabIndex={onRowClick ? 0 : undefined}
                >
                  {columns.map((col) => (
                    <td key={col.key} className={col.align ? `align-${col.align}` : ""}>
                      {col.render ? col.render(row) : (row[col.key] ?? "—")}
                    </td>
                  ))}
                </tr>
              ))}
          </tbody>
        </table>
        {loading && <LoadingState label="Loading records…" />}
        {!loading && error && <ErrorState error={error} title="Unable to load records" onRetry={onRetry} />}
        {!loading && !error && rows.length === 0 && <EmptyState title={emptyMessage} />}
      </div>

      {onPageChange && (
        <nav className="pagination" aria-label="Pagination">
          <span className="pagination__summary" aria-live="polite">
            {from}–{to} of {totalElements}
          </span>
          {onSizeChange && (
            <label className="pagination__size">
              Rows per page
              <select className="input input--sm" value={size} onChange={(e) => onSizeChange(Number(e.target.value))}>
                {pageSizeOptions.map((n) => (
                  <option key={n} value={n}>
                    {n}
                  </option>
                ))}
              </select>
            </label>
          )}
          <button
            type="button"
            className="btn btn--secondary btn--sm"
            onClick={() => onPageChange(page - 1)}
            disabled={loading || page <= 0}
          >
            Previous
          </button>
          <span>
            Page {page + 1} of {totalPages}
          </span>
          <button
            type="button"
            className="btn btn--secondary btn--sm"
            onClick={() => onPageChange(page + 1)}
            disabled={loading || page + 1 >= totalPages}
          >
            Next
          </button>
        </nav>
      )}
    </div>
  );
}
