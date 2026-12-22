import { formatDateTime } from "../../utils/format";

/**
 * Ordered transaction, case and investigation events (§12). Events are sorted
 * by timestamp here so callers can merge sources without pre-sorting.
 *
 * events: [{ id, timestamp, type: "transaction" | "alert" | "case" | "note" | "decision" | "evidence",
 *            title, description?, actor?, correlationId? }]
 */
export function Timeline({ events, order = "desc", emptyMessage = "No events recorded yet." }) {
  if (!events || events.length === 0) return <p className="muted">{emptyMessage}</p>;
  const sorted = [...events].sort((a, b) => {
    const diff = new Date(a.timestamp) - new Date(b.timestamp);
    return order === "asc" ? diff : -diff;
  });
  return (
    <ol className="timeline" aria-label="Event timeline">
      {sorted.map((ev) => (
        <li key={ev.id} className={`timeline__item timeline__item--${ev.type ?? "default"}`}>
          <span className="timeline__dot" aria-hidden="true" />
          <div className="timeline__content">
            <div className="timeline__head">
              <span className="timeline__type">{ev.type}</span>
              <time dateTime={ev.timestamp}>{formatDateTime(ev.timestamp)}</time>
            </div>
            <p className="timeline__title">{ev.title}</p>
            {ev.description && <p className="timeline__desc">{ev.description}</p>}
            {(ev.actor || ev.correlationId) && (
              <p className="timeline__meta">
                {ev.actor && <>By {ev.actor}</>}
                {ev.actor && ev.correlationId && " · "}
                {ev.correlationId && (
                  <>
                    Correlation <code>{ev.correlationId}</code>
                  </>
                )}
              </p>
            )}
          </div>
        </li>
      ))}
    </ol>
  );
}
