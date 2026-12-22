// All times are stored in UTC (§14); format for display in the user's locale.
export function formatDateTime(value) {
  if (!value) return "—";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "—";
  return new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(date);
}

export function formatAmount(amount, currency) {
  if (amount === null || amount === undefined || !currency) return "—";
  try {
    return new Intl.NumberFormat(undefined, { style: "currency", currency }).format(Number(amount));
  } catch {
    return `${amount} ${currency}`;
  }
}

// Masks identifiers in list views so tables do not show more personal data than needed.
export function maskIdentifier(value, visible = 4) {
  if (!value) return "—";
  const str = String(value);
  if (str.length <= visible) return str;
  return `${"•".repeat(Math.min(6, str.length - visible))}${str.slice(-visible)}`;
}
