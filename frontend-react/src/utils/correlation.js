// Correlation IDs tie a UI action to gateway, service and audit logs (§4.7, §13).
export function newCorrelationId() {
  if (globalThis.crypto?.randomUUID) return `ui-${globalThis.crypto.randomUUID()}`;
  return `ui-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 10)}`;
}
