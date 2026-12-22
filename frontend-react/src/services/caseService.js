import { apiClient, withIdempotencyKey } from "./apiClient";

const casePath = (id) => `/cases/${encodeURIComponent(id)}`;

// Cases (§12 pages 9 and 10). Every change returns the full, updated case.
// `version` is the version the user is looking at; the service refuses a stale one with 409.
export const caseService = {
  getCases: (params) => apiClient.get("/cases", { params }),
  getSummary: () => apiClient.get("/cases/summary"),
  getCase: (id) => apiClient.get(casePath(id)),
  getAssignees: () => apiClient.get("/cases/assignees"),
  createCase: (payload) => apiClient.post("/cases", payload, withIdempotencyKey()),
  assign: (id, { assigneeId, version }) => apiClient.post(`${casePath(id)}/assignments`, { assigneeId, version }),
  changeStatus: (id, { toStatus, reasonCode, rationale, version }) =>
    apiClient.post(`${casePath(id)}/status-changes`, { toStatus, reasonCode, rationale, version }),
  addNote: (id, body) => apiClient.post(`${casePath(id)}/notes`, { body }),
};
