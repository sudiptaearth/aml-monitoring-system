import axios from "axios";
import { tokenStore } from "./tokenStore";
import { newCorrelationId } from "../utils/correlation";
import { toApiError } from "../utils/errors";

// Shared Axios client (§17). All calls go through the API gateway at /api/v1.
//
// Auth strategy: short-lived bearer access token in memory + refresh token in an
// HttpOnly, SameSite cookie scoped to /api/v1/auth. `withCredentials` sends that
// cookie, and the XSRF settings echo the gateway's XSRF-TOKEN cookie on the
// refresh and logout calls that rely on it (§16 "Configure CSRF for cookie-based
// authentication").
export const apiClient = axios.create({
  baseURL: "/api/v1",
  timeout: 15000,
  headers: { "Content-Type": "application/json", Accept: "application/json" },
  withCredentials: true,
  xsrfCookieName: "XSRF-TOKEN",
  xsrfHeaderName: "X-XSRF-TOKEN",
});

// A bare client for the refresh call so it never passes through the 401
// interceptor below (no infinite refresh loops).
export const refreshClient = axios.create({
  baseURL: "/api/v1",
  timeout: 15000,
  withCredentials: true,
  xsrfCookieName: "XSRF-TOKEN",
  xsrfHeaderName: "X-XSRF-TOKEN",
});

let onSessionExpired = () => {};
export function setSessionExpiredHandler(handler) {
  onSessionExpired = typeof handler === "function" ? handler : () => {};
}

// Single in-flight refresh shared by every request that hit a 401 at once.
let refreshPromise = null;
export function refreshAccessToken() {
  if (!refreshPromise) {
    refreshPromise = refreshClient
      .post("/auth/refresh", null, { headers: { "X-Correlation-Id": newCorrelationId() } })
      .then((res) => {
        const token = res.data?.accessToken;
        if (!token) throw new Error("No access token in refresh response");
        tokenStore.set(token);
        return token;
      })
      .finally(() => {
        refreshPromise = null;
      });
  }
  return refreshPromise;
}

const NO_REFRESH_PATHS = ["/auth/login", "/auth/refresh", "/auth/logout"];

apiClient.interceptors.request.use((config) => {
  const token = tokenStore.get();
  config.headers = config.headers ?? {};
  if (token && !config.headers.Authorization) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  if (!config.headers["X-Correlation-Id"]) {
    config.headers["X-Correlation-Id"] = newCorrelationId();
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const original = error.config;
    const status = error.response?.status;
    const skip = !original || original._retried || NO_REFRESH_PATHS.some((p) => original.url?.startsWith(p));

    // Retry each request at most once after a single refresh attempt.
    if (status === 401 && !skip) {
      original._retried = true;
      try {
        const token = await refreshAccessToken();
        original.headers = { ...original.headers, Authorization: `Bearer ${token}` };
        return apiClient(original);
      } catch {
        tokenStore.clear();
        onSessionExpired();
        return Promise.reject(toApiError(error));
      }
    }
    return Promise.reject(toApiError(error));
  },
);

// Idempotency keys for sensitive POSTs (§13: "Use idempotency keys for event
// ingestion and sensitive operations").
export function withIdempotencyKey(config = {}) {
  const key = globalThis.crypto?.randomUUID?.() ?? newCorrelationId();
  return { ...config, headers: { ...(config.headers ?? {}), "Idempotency-Key": key } };
}
