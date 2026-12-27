import { apiClient } from "./apiClient";

export const notificationService = {
  list: (params) => apiClient.get("/notifications", { params }),
  markRead: (id) => apiClient.post(`/notifications/${encodeURIComponent(id)}/read`),
};
