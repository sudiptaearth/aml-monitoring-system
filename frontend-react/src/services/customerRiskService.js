import { apiClient } from "./apiClient";

export const customerRiskService = {
  search: (params) => apiClient.get("/customers", { params }),
  getRiskProfile: (customerId) => apiClient.get(`/customers/${encodeURIComponent(customerId)}/risk-profile`),
  getRiskFactors: () => apiClient.get("/customers/risk-factors"),
  startReview: (customerId, payload) =>
    apiClient.post(`/customers/${encodeURIComponent(customerId)}/risk-reviews`, payload),
  recordAssessment: (customerId, payload) =>
    apiClient.post(`/customers/${encodeURIComponent(customerId)}/risk-assessments`, payload),
};
