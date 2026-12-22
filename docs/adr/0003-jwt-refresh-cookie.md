# ADR 0003: JWT access token plus rotating refresh token in an HttpOnly cookie

- Status: Accepted (2026-12-21)

## Context
§16 requires signed tokens with issuer, audience and expiry checks, short-lived access, secure refresh and logout,
and CSRF protection when cookies are used.

## Decision
- The identity service issues a signed JWT access token (15 minutes) returned in the response body. The React app keeps
  it in memory only (never in localStorage).
- A refresh token (opaque, random, stored hashed in `refresh_tokens`) is set as an `HttpOnly; Secure; SameSite=Strict`
  cookie scoped to `/api/v1/auth`. Every refresh rotates it; reuse of a rotated token revokes the whole session.
- Only the refresh and logout endpoints read the cookie, so only they need CSRF protection (double-submit token header).
- The gateway validates signature, issuer, audience and expiry; each service re-checks authorisation with method-level
  security (gateway checks are not trusted alone).

## Consequences
- A page reload restores the session through one refresh call.
- Logout revokes the refresh token server-side; the access token simply expires.
- Enterprise SSO/OIDC is out of scope for the training build (scorecard N/A with reason).
