# Identity service API

This guide describes the APIs currently implemented by the identity service. Examples use synthetic local demo data.
The identity service authenticates users and issues tokens; the gateway and each business service validate access
tokens and enforce their own permissions.

## Before you begin

1. Start the project as described in [RUNNING.md](../RUNNING.md). Wait for `FD-AML is running`.
2. In Postman, create a variable named `baseUrl` with value `http://localhost:8080/api/v1`.
3. Use **Body > raw > JSON** for requests with a JSON body. Postman sets `Content-Type: application/json`.
4. For protected APIs, set **Authorization > Bearer Token** to the `accessToken` returned by login.

The local launcher seeds demo users when configured to do so. Their common local-only password is `Demo@2026!`.
This guide uses `analyst` and `admin`; the admin role is required for the user and role administration APIs.
If an existing database already contains users, their passwords are not overwritten on restart.

**Important:** Response values below are examples. IDs, timestamps, tokens, user details and counts depend on the
database. Never share real access tokens, refresh cookies or passwords.

## API summary

| Method | Path | Purpose | Authorization |
|---|---|---|---|
| POST | `/auth/login` | Authenticate and start a session | None |
| POST | `/auth/refresh` | Rotate refresh token and issue an access token | Refresh and CSRF cookies plus CSRF header |
| POST | `/auth/logout` | Revoke refresh session and clear cookies | CSRF required when refresh cookie is present |
| GET | `/auth/me` | Get current user profile | Bearer token |
| GET | `/users` | List users | Admin bearer token |
| GET | `/roles` | List roles | Admin bearer token |
| PUT | `/users/{userId}/roles` | Replace a user's roles | Admin bearer token |
| PUT | `/users/{userId}/status` | Change a user's status | Admin bearer token |

All paths above are relative to `{{baseUrl}}`.

## 1. Login

**POST** `{{baseUrl}}/auth/login`

Authenticates an active user, creates a session and returns an access token. No bearer token is needed.

**Request body**

```json
{
  "username": "analyst",
  "password": "Demo@2026!"
}
```

**Response: 200 OK**

```json
{
  "accessToken": "<access-token>",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "expiresAt": "2026-12-23T12:15:00Z",
  "user": {
    "userId": "USR-101",
    "username": "analyst",
    "displayName": "Arjun Analyst",
    "team": "AML Team A",
    "roles": ["AML_ANALYST"],
    "mfaEnabled": false
  }
}
```

The response also sets `fdaml_refresh` (HttpOnly, path `/api/v1/auth`) and `XSRF-TOKEN` cookies. Keep both in
Postman's cookie jar for refresh and logout. The default access-token lifetime is 15 minutes.

Invalid credentials or a locked or disabled account return `401 INVALID_CREDENTIALS`; missing required fields return
`400 VALIDATION_FAILED`. By default, five failed login attempts lock an account.

## 2. Refresh

**POST** `{{baseUrl}}/auth/refresh`

Issues a new access token and rotates the refresh token. There is no request body. Use the cookies from the latest
login or refresh response and add the header:

```text
X-XSRF-TOKEN: <current XSRF-TOKEN cookie value>
```

In Postman, use **Cookies** for the gateway host to find `XSRF-TOKEN`; copy its value to the header. Postman sends
`fdaml_refresh` and `XSRF-TOKEN` from its cookie jar. Avoid sending an expired bearer token for this request.

**Response: 200 OK** has the same JSON shape as login, with a new access token. Both cookies are replaced; use the
new CSRF cookie value on the next refresh or logout.

A missing, expired, revoked or already-used refresh token returns `401 UNAUTHENTICATED`. A missing or mismatched CSRF
header when a refresh cookie is present returns `403 CSRF_TOKEN_INVALID`. Reusing a rotated refresh token revokes
its session.

## 3. Logout

**POST** `{{baseUrl}}/auth/logout`

Revokes the session associated with the refresh cookie and clears both cookies. There is no request body. If the
refresh cookie is present, send the cookies and the same `X-XSRF-TOKEN` header as for refresh.

**Response: 204 No Content** with an empty body. Logout is idempotent: a missing refresh cookie also returns 204.
A missing or mismatched CSRF header when a refresh cookie is present returns `403 CSRF_TOKEN_INVALID`.

Logout prevents further refresh; an already-issued access token can remain valid until it expires. Log in again before
testing protected APIs.

## 4. Current user

**GET** `{{baseUrl}}/auth/me`

Returns the active user identified by the bearer token. No request body.

**Response: 200 OK**

```json
{
  "userId": "USR-101",
  "username": "analyst",
  "displayName": "Arjun Analyst",
  "team": "AML Team A",
  "roles": ["AML_ANALYST"],
  "mfaEnabled": false
}
```

A missing, invalid or expired token, or an inactive user, returns `401 UNAUTHENTICATED`.

## Administrator setup

Log in with the local demo username `admin` and password `Demo@2026!`, then use the returned access token for the
remaining endpoints. The `COMPLIANCE_ADMIN` role is required. Logging in as another user changes the cookies stored
for this host; use the latest cookies if testing refresh or logout.

## 5. List users

**GET** `{{baseUrl}}/users`

Returns an array of users. No request body. Password hashes and refresh tokens are not returned.

**Response: 200 OK**, abbreviated to one example user:

```json
[
  {
    "userId": "USR-101",
    "username": "analyst",
    "displayName": "Arjun Analyst",
    "team": "AML Team A",
    "roles": ["AML_ANALYST"],
    "status": "ACTIVE",
    "mfaEnabled": false,
    "failedLoginCount": 0,
    "lastLoginAt": null
  }
]
```

`lastLoginAt` is a UTC timestamp after a successful login, or `null` if the user has not logged in.

## 6. List roles

**GET** `{{baseUrl}}/roles`

Returns an array of available roles. No request body.

**Response: 200 OK**, abbreviated to one example role:

```json
[
  {
    "code": "AML_ANALYST",
    "name": "AML Analyst",
    "description": "Review alerts, examine patterns and document findings"
  }
]
```

The seeded role codes are `COMPLIANCE_ADMIN`, `AML_ANALYST`, `SENIOR_INVESTIGATOR`, `COMPLIANCE_MANAGER`,
`FRAUD_ANALYST`, `AUDITOR`, and `READ_ONLY_MANAGEMENT`.

## 7. Change user roles

**PUT** `{{baseUrl}}/users/USR-106/roles`

Replaces the specified user's complete role list. Use a user ID from `GET /users`, not a username. The demo ID
`USR-106` identifies the read-only management user.

**Request body**

```json
{
  "roles": ["READ_ONLY_MANAGEMENT"],
  "reasonCode": "ACCESS_REVIEW"
}
```

**Response: 200 OK**

```json
{
  "userId": "USR-106",
  "username": "viewer",
  "displayName": "Vani Viewer",
  "team": "Management",
  "roles": ["READ_ONLY_MANAGEMENT"],
  "status": "ACTIVE",
  "mfaEnabled": false,
  "failedLoginCount": 0,
  "lastLoginAt": null
}
```

The list must contain 1-7 existing role codes. A role change revokes the target user's refresh sessions; they must
sign in again for a token with the new roles. Existing access tokens can remain valid until expiry. An administrator
cannot change their own roles.

## 8. Change user status

**PUT** `{{baseUrl}}/users/USR-106/status`

Changes a user's account status. The example activates or unlocks the demo viewer.

**Request body**

```json
{
  "status": "ACTIVE",
  "reasonCode": "UNLOCK_REQUEST"
}
```

**Response: 200 OK** has the same user object shape as the role-change response above, with the updated `status`.
Allowed status values are `ACTIVE`, `LOCKED`, and `DISABLED`. Setting `ACTIVE` also clears the failed-login count.
Locking or disabling revokes refresh sessions; already-issued access tokens can remain valid until expiry.
An administrator cannot change their own status.

For both administrator changes, allowed reason codes are `JOINER`, `MOVER`, `LEAVER`, `ACCESS_REVIEW`,
`UNLOCK_REQUEST`, `SECURITY_INCIDENT`, and `CORRECTION`.

## Common errors

Example response:

```json
{
  "timestamp": "2026-12-23T12:00:00Z",
  "status": 401,
  "code": "INVALID_CREDENTIALS",
  "message": "The username or password is incorrect, or the account is locked",
  "correlationId": "example-correlation-id"
}
```

| HTTP status | Meaning |
|---|---|
| 400 | Invalid or missing fields, unknown role, or invalid JSON |
| 401 | Missing/invalid access token, invalid credentials, or unusable refresh session |
| 403 | Insufficient permissions or failed CSRF check |
| 404 | Target user does not exist |
| 422 | Business rule violation, such as an administrator changing their own access |

## Current limitations

- MFA is represented by a flag but no MFA verification flow is implemented.
- Enterprise SSO and user registration or password recovery APIs are not implemented.
- Refresh-session revocation does not immediately invalidate an already-issued access token at the gateway or other
  services; those tokens normally expire after 15 minutes.
- Default passwords and signing configuration are for local training only and must be replaced for real deployments.
