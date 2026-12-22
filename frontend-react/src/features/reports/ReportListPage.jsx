import { PlaceholderScreen } from "../../components/common/PlaceholderScreen";
import { SCREENS } from "../../config/screens";
import { ROLE_GROUPS } from "../../config/roles";

// Entry point for the Reports nav item: report list with links to preparation
// (screen 14) and approval (screen 15).
export function ReportListPage() {
  return (
    <PlaceholderScreen
      screen={{ ...SCREENS.reportApproval, title: "Compliance Reports", purpose: "Drafts, reports awaiting approval, submissions and acknowledgments." }}
      breadcrumbs={[{ label: "Reports" }]}
      actions={[{ label: "Prepare report", to: "/reports/new", roles: ROLE_GROUPS.REVIEWERS }]}
    />
  );
}
