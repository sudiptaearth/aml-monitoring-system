import { apiClient } from "./apiClient";

export const dashboardService = {
  getSummary: () => apiClient.get("/dashboard/summary", { timeout: 30000 }),
  getAlertAnalytics: () => apiClient.get("/alerts/analytics", { timeout: 30000 }),
  getCaseAnalytics: () => apiClient.get("/cases/analytics", { timeout: 30000 }),
};
