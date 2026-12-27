import { apiClient } from "./apiClient";

export const transactionService = {
  search: (params) => apiClient.get("/transactions", { params }),
  get: (id) => apiClient.get(`/transactions/${encodeURIComponent(id)}`),
  getMonitoring: (id) => apiClient.get(`/transactions/${encodeURIComponent(id)}/monitoring-results`),
  getSummary: () => apiClient.get("/transactions/summary"),
};
