// Maps any failure to a message that is safe to show. Never surface stack
// traces, tokens or raw server payloads in the UI (§17 UI standards).
const STATUS_MESSAGES = {
  400: "The request was not valid. Check the fields and try again.",
  401: "Your session has ended. Please sign in again.",
  403: "You do not have permission to do this.",
  404: "The record was not found or you do not have access to it.",
  409: "This record changed or is in a state that does not allow this action.",
  422: "The request breaks a business rule. Review the details and try again.",
  429: "Too many requests. Please wait a moment and try again.",
};

export const NOT_AVAILABLE_YET = "NOT_AVAILABLE_YET";

// Proxies can join repeated headers as "a, a"; show one reference only.
function firstValue(value) {
  return typeof value === "string" ? value.split(",")[0].trim() || undefined : undefined;
}

export class ApiError extends Error {
  constructor({ status = 0, code = "UNKNOWN", message, correlationId, fieldErrors } = {}) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.correlationId = correlationId;
    this.fieldErrors = fieldErrors ?? {};
  }
}

// The backend error contract (§13): { timestamp, status, code, message, correlationId }.
// Only the code and correlation ID are trusted from the server; the visible text
// comes from this table so a leaky server message never reaches the screen.
export function toApiError(error) {
  if (error instanceof ApiError) return error;
  const response = error?.response;
  if (!response) {
    const timedOut = error?.code === "ECONNABORTED";
    return new ApiError({
      status: 0,
      code: timedOut ? "TIMEOUT" : "NETWORK",
      message: timedOut
        ? "The server took too long to respond. Please try again."
        : "Unable to reach the server. Check your connection and try again.",
    });
  }
  const body = response.data && typeof response.data === "object" ? response.data : {};
  const status = response.status;
  const correlationId = firstValue(body.correlationId ?? response.headers?.["x-correlation-id"]);
  // A 404 without the §13 error body means no service handles this endpoint yet (the screen's
  // backend arrives in a later build), not that a record is missing: say so honestly.
  if (status === 404 && typeof body.code !== "string") {
    return new ApiError({
      status,
      code: NOT_AVAILABLE_YET,
      message: "This part of the system is not built yet. It arrives in a later build.",
      correlationId,
    });
  }
  return new ApiError({
    status,
    code: typeof body.code === "string" ? body.code : `HTTP_${status}`,
    message: STATUS_MESSAGES[status] ?? "Something went wrong. Please try again.",
    correlationId,
    fieldErrors: status === 400 || status === 422 ? sanitizeFieldErrors(body.fieldErrors) : undefined,
  });
}

function sanitizeFieldErrors(fieldErrors) {
  if (!fieldErrors || typeof fieldErrors !== "object") return undefined;
  return Object.fromEntries(
    Object.entries(fieldErrors)
      .filter(([, v]) => typeof v === "string")
      .map(([k, v]) => [k, v.slice(0, 200)]),
  );
}
