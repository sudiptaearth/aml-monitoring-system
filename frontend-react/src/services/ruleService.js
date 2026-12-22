import { apiClient, withIdempotencyKey } from "./apiClient";

const versionsPath = (code) => `/rules/${encodeURIComponent(code)}/versions`;

// Rules (§12 page 7). One person proposes new thresholds, another approves or rejects them.
export const ruleService = {
  list: () => apiClient.get("/rules"),
  proposeChange: (code, { parameters, reason }) =>
    apiClient.post(versionsPath(code), { parameters, reason }, withIdempotencyKey()),
  decide: (code, version, approve) =>
    apiClient.post(`${versionsPath(code)}/${version}/decision`, { approve }, withIdempotencyKey()),
};
