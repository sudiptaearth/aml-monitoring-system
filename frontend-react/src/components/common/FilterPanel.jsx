import { useEffect, useId, useState } from "react";

/**
 * Reusable date, status, severity and owner filters (§12). Edits stay local
 * until "Apply", so each change does not fire a server query.
 *
 * fields: [{ name, label, type: "text" | "select" | "date" | "dateRange", options? }]
 * A "dateRange" field writes `${name}From` and `${name}To`.
 */
export function FilterPanel({ fields, values, onApply, onReset }) {
  const baseId = useId();
  const [draft, setDraft] = useState(values ?? {});

  useEffect(() => {
    setDraft(values ?? {});
  }, [values]);

  function set(name, value) {
    setDraft((d) => ({ ...d, [name]: value }));
  }

  function handleSubmit(event) {
    event.preventDefault();
    onApply?.(draft);
  }

  function handleReset() {
    const cleared = {};
    setDraft(cleared);
    (onReset ?? onApply)?.(cleared);
  }

  const dateRangeInvalid = fields
    .filter((f) => f.type === "dateRange")
    .some((f) => draft[`${f.name}From`] && draft[`${f.name}To`] && draft[`${f.name}From`] > draft[`${f.name}To`]);

  return (
    <form className="filter-panel" onSubmit={handleSubmit} role="search" aria-label="Filters">
      {fields.map((f) => {
        const id = `${baseId}-${f.name}`;
        if (f.type === "dateRange") {
          return (
            <fieldset key={f.name} className="field field--inline">
              <legend className="field__label">{f.label}</legend>
              <label className="sr-only" htmlFor={`${id}-from`}>
                {f.label} from
              </label>
              <input
                id={`${id}-from`}
                type="date"
                className="input"
                value={draft[`${f.name}From`] ?? ""}
                onChange={(e) => set(`${f.name}From`, e.target.value)}
              />
              <span aria-hidden="true">to</span>
              <label className="sr-only" htmlFor={`${id}-to`}>
                {f.label} to
              </label>
              <input
                id={`${id}-to`}
                type="date"
                className="input"
                value={draft[`${f.name}To`] ?? ""}
                onChange={(e) => set(`${f.name}To`, e.target.value)}
              />
            </fieldset>
          );
        }
        return (
          <label key={f.name} className="field" htmlFor={id}>
            <span className="field__label">{f.label}</span>
            {f.type === "select" ? (
              <select id={id} className="input" value={draft[f.name] ?? ""} onChange={(e) => set(f.name, e.target.value)}>
                <option value="">All</option>
                {f.options.map((o) => (
                  <option key={o.value} value={o.value}>
                    {o.label}
                  </option>
                ))}
              </select>
            ) : (
              <input
                id={id}
                type={f.type === "date" ? "date" : "text"}
                className="input"
                value={draft[f.name] ?? ""}
                placeholder={f.placeholder}
                onChange={(e) => set(f.name, e.target.value)}
              />
            )}
          </label>
        );
      })}
      <div className="filter-panel__actions">
        {dateRangeInvalid && (
          <p className="field__error" role="alert">
            The start date must be on or before the end date.
          </p>
        )}
        <button type="submit" className="btn btn--primary" disabled={dateRangeInvalid}>
          Apply filters
        </button>
        <button type="button" className="btn btn--secondary" onClick={handleReset}>
          Reset
        </button>
      </div>
    </form>
  );
}
