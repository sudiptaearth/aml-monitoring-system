import { apiClient, withIdempotencyKey } from "./apiClient";

const alertPath = (id) => `/alerts/${encodeURIComponent(id)}`;

// Alerts (§12 pages 5 and 6). `version` is the version the user is looking at;
// the service refuses a stale one with 409.
export const alertService = {
  getAlerts: (params) => apiClient.get("/alerts", { params }),
  getSummary: () => apiClient.get("/alerts/summary"),
  getAlertById: (id) => apiClient.get(alertPath(id)),
  getAssignees: () => apiClient.get("/alerts/assignees"),
  assign: (id, { assigneeId, version }) => apiClient.post(`${alertPath(id)}/assignments`, { assigneeId, version }),
  recordDisposition: (id, { outcome, rationale, version }) =>
    apiClient.post(`${alertPath(id)}/dispositions`, { outcome, rationale, version }, withIdempotencyKey()),
};
