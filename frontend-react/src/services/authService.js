import { apiClient } from "./apiClient";

export const authService = {
  login: (credentials) => apiClient.post("/auth/login", credentials),
  verifyMfa: (payload) => apiClient.post("/auth/mfa/verify", payload),
  logout: () => apiClient.post("/auth/logout"),
  me: () => apiClient.get("/auth/me"),
};
