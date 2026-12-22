import { createBrowserRouter, Outlet } from "react-router-dom";
import { ProtectedRoute } from "./ProtectedRoute";
import { AuthLayout } from "../layouts/AuthLayout";
import { AnalystLayout } from "../layouts/AnalystLayout";
import { InvestigatorLayout } from "../layouts/InvestigatorLayout";
import { AdminLayout } from "../layouts/AdminLayout";
import { SCREENS as S } from "../config/screens";

import { LoginPage } from "../features/auth/LoginPage";
import { DashboardPage } from "../features/dashboard/DashboardPage";
import { RiskProfilePage } from "../features/risk-profiles/RiskProfilePage";
import { TransactionExplorerPage } from "../features/transactions/TransactionExplorerPage";
import { AlertQueuePage } from "../features/alerts/AlertQueuePage";
import { AlertDetailsPage } from "../features/alerts/AlertDetailsPage";
import { RuleManagementPage } from "../features/rules/RuleManagementPage";
import { CaseQueuePage } from "../features/cases/CaseQueuePage";
import { InvestigationListPage } from "../features/investigations/InvestigationListPage";
import { InvestigationWorkspacePage } from "../features/investigations/InvestigationWorkspacePage";
import { EvidencePage } from "../features/investigations/EvidencePage";
import { ReportListPage } from "../features/reports/ReportListPage";
import { ReportPreparationPage } from "../features/reports/ReportPreparationPage";
import { ReportApprovalPage } from "../features/reports/ReportApprovalPage";
import { OperationalAnalyticsPage } from "../features/analytics/OperationalAnalyticsPage";
import { AuditPage } from "../features/audit/AuditPage";
import { UserAdminPage } from "../features/admin/UserAdminPage";
import { NotificationsPage } from "../features/notifications/NotificationsPage";
import { SystemSettingsPage } from "../features/admin/SystemSettingsPage";
import { AccessDeniedPage } from "../features/errors/AccessDeniedPage";
import { NotFoundPage } from "../features/errors/NotFoundPage";
import { RouteErrorPage } from "../features/errors/RouteErrorPage";

// Wraps a page in a role guard taken from the screen registry.
const guard = (screen, element) => <ProtectedRoute roles={screen.roles}>{element}</ProtectedRoute>;

// Route table (§12, §17). Paths are relative to "/". Screens that are not built yet
// (reports, analytics, notifications, settings) say so and are not in the menu.
export const routes = [
  {
    errorElement: <RouteErrorPage />,
    children: [
      {
        element: <AuthLayout />,
        children: [{ path: "/login", element: <LoginPage /> }],
      },
      {
        path: "/",
        element: (
          <ProtectedRoute>
            <Outlet />
          </ProtectedRoute>
        ),
        children: [
          {
            element: <AnalystLayout />,
            children: [
              { index: true, element: guard(S.dashboard, <DashboardPage />) },
              { path: "risk-profiles", element: guard(S.riskProfile, <RiskProfilePage />) },
              { path: "risk-profiles/:customerId", element: guard(S.riskProfile, <RiskProfilePage />) },
              { path: "transactions", element: guard(S.transactions, <TransactionExplorerPage />) },
              { path: "alerts", element: guard(S.alertQueue, <AlertQueuePage />) },
              { path: "alerts/:alertId", element: guard(S.alertDetails, <AlertDetailsPage />) },
              { path: "rules", element: guard(S.rules, <RuleManagementPage />) },
              { path: "reports", element: guard(S.reportApproval, <ReportListPage />) },
              { path: "reports/new", element: guard(S.reportPreparation, <ReportPreparationPage />) },
              { path: "reports/:reportId", element: guard(S.reportApproval, <ReportApprovalPage />) },
              { path: "analytics", element: guard(S.analytics, <OperationalAnalyticsPage />) },
              { path: "audit", element: guard(S.audit, <AuditPage />) },
              { path: "notifications", element: guard(S.notifications, <NotificationsPage />) },
              { path: "access-denied", element: <AccessDeniedPage /> },
              { path: "*", element: <NotFoundPage /> },
            ],
          },
          {
            element: <InvestigatorLayout />,
            children: [
              { path: "cases", element: guard(S.caseQueue, <CaseQueuePage />) },
              { path: "investigations", element: guard(S.caseQueue, <InvestigationListPage />) },
              { path: "investigations/:caseId", element: guard(S.investigationWorkspace, <InvestigationWorkspacePage />) },
              { path: "investigations/:caseId/evidence", element: guard(S.evidence, <EvidencePage />) },
            ],
          },
          {
            path: "admin",
            element: <AdminLayout />,
            children: [
              { path: "users", element: guard(S.users, <UserAdminPage />) },
              { path: "settings", element: guard(S.settings, <SystemSettingsPage />) },
            ],
          },
        ],
      },
    ],
  },
];

export const router = createBrowserRouter(routes);
