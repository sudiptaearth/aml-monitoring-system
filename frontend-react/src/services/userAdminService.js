import { apiClient } from "./apiClient";

// Users & Roles administration (§12 page 18). Compliance Administrators only;
// identity-service enforces that on every call.
export const userAdminService = {
  listUsers: () => apiClient.get("/users"),
  listRoles: () => apiClient.get("/roles"),
  updateRoles: (userId, roles, reasonCode) => apiClient.put(`/users/${encodeURIComponent(userId)}/roles`, { roles, reasonCode }),
  updateStatus: (userId, status, reasonCode) =>
    apiClient.put(`/users/${encodeURIComponent(userId)}/status`, { status, reasonCode }),
};

// Reason codes (not free text) so the audit trail never holds personal narrative.
export const ADMIN_REASONS = [
  { value: "JOINER", label: "New joiner" },
  { value: "MOVER", label: "Changed job or team" },
  { value: "LEAVER", label: "Leaving" },
  { value: "ACCESS_REVIEW", label: "Periodic access review" },
  { value: "UNLOCK_REQUEST", label: "Unlock request" },
  { value: "SECURITY_INCIDENT", label: "Security incident" },
  { value: "CORRECTION", label: "Correcting a mistake" },
];
