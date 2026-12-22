import { apiClient } from "./apiClient";

export const auditService = {
  search: (params) => apiClient.get("/audit-events", { params }),
};
