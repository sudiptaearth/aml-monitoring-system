# FD-AML compliance portal (frontend-react)

React 19 + Vite single-page app for the FD-AML system. It talks only to the
API gateway at `/api/v1` (case study §13).

## Run

```bash
npm install
npm run dev          # http://localhost:5173, proxies /api to VITE_GATEWAY_URL (default http://localhost:8080)
npm test             # Vitest + Testing Library
npm run lint
npm run build        # production bundle in dist/
```

No backend yet? Start with `VITE_AUTH_MOCK=true npm run dev` (in PowerShell
`$env:VITE_AUTH_MOCK="true"; npm run dev`) and pick a role on
the login page. The mock only exists in dev builds; data screens will show
their error state until the services are running.

## Structure (case study §11)

```
src/
  app/          App.jsx, router.jsx, ProtectedRoute.jsx
  layouts/      AuthLayout, AnalystLayout, InvestigatorLayout, AdminLayout (+ AppShell)
  components/common/
                Header, Sidebar, PageHeader, DataTable, StatusBadge, RiskBadge,
                FilterPanel, Timeline, EvidenceViewer, DecisionDialog,
                AuditTable, ConfirmDialog, Modal, StateViews, PlaceholderScreen
  features/     auth, dashboard, customers, transactions, risk-profiles, rules,
                alerts, cases, investigations, reports, audit, analytics,
                admin, notifications, errors
  config/       roles.js, navigation.js, screens.js (registry of the screens)
  context/      AuthContext.jsx
  services/     apiClient.js, tokenStore.js, one service module per domain
  hooks/        useAuth, useApiQuery, usePagedQuery
  utils/        errors (safe messages), format, correlation IDs
  styles/       index.css (design tokens + components)
```

## Auth strategy

- Access token: short-lived JWT, kept in memory only (`tokenStore`), sent as a
  bearer header.
- Refresh token: HttpOnly cookie set by the identity service; `withCredentials`
  plus the `XSRF-TOKEN` / `X-XSRF-TOKEN` pair cover CSRF for the cookie calls.
- On a 401 the client makes one shared refresh call and retries each request
  once. A failed refresh clears the session and returns to login, so there is
  no refresh loop.
- Every request carries an `X-Correlation-Id`; sensitive POSTs carry an
  `Idempotency-Key`.

Route guards only shape navigation. Each backend service must enforce
authorization and state transitions itself.

## Screen status

All screens in the menu work against the API. Two parts depend on settings that are off by default: uploading evidence
files, and alerts from customer risk screening. See [the deployment guide](../docs/deployment.md#optional-evidence-and-risk-features).

Only System Settings (20) isn't built. Its route shows a placeholder from `src/config/screens.js` and it isn't in the menu.
[RUNNING.md](../RUNNING.md#what-is-not-built-yet) lists what is still missing inside the other screens.
