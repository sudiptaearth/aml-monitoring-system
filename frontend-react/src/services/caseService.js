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
  addEvidence: (id, payload) => apiClient.post(`${casePath(id)}/evidence`, payload),
  listEvidenceFiles: (id) => apiClient.get(`${casePath(id)}/evidence-files`),
  uploadEvidenceFile: (id, file, version, documentId) => {
    const body = new FormData();
    body.append("file", file);
    const suffix = documentId ? `/${encodeURIComponent(documentId)}/versions` : "";
    return apiClient.post(`${casePath(id)}/evidence-files${suffix}`, body, {
      params: { caseVersion: version }, timeout: 45000, headers: { "Content-Type": undefined },
    });
  },
  downloadEvidenceFile: (id, documentId, version) =>
    apiClient.get(`${casePath(id)}/evidence-files/${encodeURIComponent(documentId)}/versions/${version}`, {
      responseType: "blob", headers: { Accept: "application/octet-stream, application/json" }, timeout: 45000,
    }),
  recordDecision: (id, payload) => apiClient.post(`${casePath(id)}/decisions`, payload),
  createTask: (id, payload) => apiClient.post(`${casePath(id)}/tasks`, payload),
  completeTask: (id, taskId, version) =>
    apiClient.post(`${casePath(id)}/tasks/${encodeURIComponent(taskId)}/complete`, { version }),
  getTaskReminders: (params) => apiClient.get("/tasks/reminders", { params }),
};
