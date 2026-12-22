/** "windowHours" becomes "Window hours". */
export function parameterLabel(name) {
  const words = name.replace(/([A-Z])/g, " $1").toLowerCase();
  return words.charAt(0).toUpperCase() + words.slice(1);
}

function text(value) {
  if (value !== null && typeof value === "object") {
    return Object.entries(value)
      .map(([k, v]) => `${k} ${text(v)}`)
      .join(", ");
  }
  return typeof value === "number" ? value.toLocaleString() : String(value);
}

/** A rule version's parameters as readable lines instead of raw JSON. */
export function RuleParameters({ parameters }) {
  return (
    <ul className="plain-list">
      {Object.entries(parameters ?? {}).map(([name, value]) => (
        <li key={name}>
          {parameterLabel(name)}: {text(value)}
        </li>
      ))}
    </ul>
  );
}
