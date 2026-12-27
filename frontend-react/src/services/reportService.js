import { apiClient, withIdempotencyKey } from "./apiClient";

const path = (id) => `/compliance-reports/${encodeURIComponent(id)}`;

export const reportService = {
  list: (params) => apiClient.get("/compliance-reports", { params }),
  get: (id) => apiClient.get(path(id)),
  exportCsv: (id) => apiClient.get(`${path(id)}/export`, {
    responseType: "blob", headers: { Accept: "text/csv, application/json" },
  }),
  exportPdf: (id) => apiClient.get(`${path(id)}/export/pdf`, {
    responseType: "blob", headers: { Accept: "application/pdf, application/json" },
  }),
  create: (body, config = withIdempotencyKey()) => apiClient.post("/compliance-reports", body, config),
  edit: (id, body) => apiClient.put(path(id), body),
  transition: (id, action, body) => apiClient.post(`${path(id)}/${action}`, body),
  amend: (id, version, config = withIdempotencyKey()) => apiClient.post(`${path(id)}/amend`, { version }, config),
};
